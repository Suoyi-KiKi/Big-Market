package com.kiki.domain.strategy.service.armory;

import com.kiki.domain.strategy.model.entity.StrategyAwardEntity;
import com.kiki.domain.strategy.model.entity.StrategyEntity;
import com.kiki.domain.strategy.model.entity.StrategyRuleEntity;
import com.kiki.domain.strategy.repository.IStrategyRepository;
import com.kiki.types.common.Constants;
import com.kiki.types.enums.ResponseCode;
import com.kiki.types.exception.AppException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;


@Slf4j
@Service
public class StrategyArmoy implements IStrategyArmory{


    @Resource
    private IStrategyRepository repository;



    @Override
    public void assembleLotteryStrategy(Long strategyId) {
        // 根据提供的策略id 去数据库的策略表中查询奖品信息（包括策略ID、奖品ID、奖品总数、奖品剩余、奖品概率）
        List<StrategyAwardEntity> strategyAwardEntities = repository.queryStrategyAwardList(strategyId);

        if(strategyAwardEntities != null && strategyAwardEntities.isEmpty()) {
            log.warn("未查询到该策略ID下的奖品信息");
            return;
        }
        assembleLotteryStrategy(String.valueOf(strategyId),strategyAwardEntities);


        //查询策略中是否配置了rule_weight ，配置了rule_weight 才能进行具体的规则配置
        StrategyEntity strategyEntity = repository.queryStrategyEntityByStrategyId(strategyId);
        String rule_weight = strategyEntity.getRuleWeigh();
        if(rule_weight == null) return;


        //然后去strategy_rule数据库中将对应的规则查询出来 5000:1001 1002 1003
        StrategyRuleEntity strategyRuleEntity = repository.queryStrategyRule(strategyId,rule_weight);

        if(strategyRuleEntity == null){
            log.error(ResponseCode.STRATEGY_RULE_EIGHT_IS_NULL.getInfo());
            throw new AppException(ResponseCode.STRATEGY_RULE_EIGHT_IS_NULL.getCode(),ResponseCode.STRATEGY_RULE_EIGHT_IS_NULL.getInfo());
        }
        Map<String, List<Integer>> ruleWeightValues = strategyRuleEntity.getRuleWeightValues();
        Set<String> keys = ruleWeightValues.keySet();
        for(String key:keys){
            List<Integer> ruleValues = ruleWeightValues.get(key);
            ArrayList<StrategyAwardEntity> strategyAwardEntitiesClone = new ArrayList<>(strategyAwardEntities);
            strategyAwardEntitiesClone.removeIf(entity -> !ruleValues.contains(entity.getAwardId()));
            assembleLotteryStrategy(String.valueOf(strategyId).concat("_").concat(key),strategyAwardEntitiesClone);
        }

    }


    private void assembleLotteryStrategy(String key,List<StrategyAwardEntity> strategyAwardEntities){
        String strategyAwardKey = key;

        for (StrategyAwardEntity awardEntity : strategyAwardEntities) {
            Integer awardId = awardEntity.getAwardId();

            String rateField = "award_" + awardId + "_rate";
            String countField = "award_" + awardId + "_count";
            String surplusField = "award_" + awardId + "_surplus";

            // 将数值转为字符串存储，保证类型一致性
            String rateValue = awardEntity.getAwardRate().toString();
            String countValue = awardEntity.getAwardCount().toString();
            String surplusValue = awardEntity.getAwardCountSurplus().toString();

            // 存入策略维度的Map（Redisson的RMap）
            repository.storeRedisAddToMap(strategyAwardKey, rateField, rateValue);
            repository.storeRedisAddToMap(strategyAwardKey, countField, countValue);
            repository.storeRedisAddToMap(strategyAwardKey, surplusField, surplusValue);
        }
    }

    @Override
    public Integer getRandomAwardId(Long StrategyId, String weight) {

        String strategyConfigKey;
        // 1. 获取策略下的奖品配置
        if (null != weight)  strategyConfigKey = String.valueOf(StrategyId).concat("_").concat(weight.toString());
        else strategyConfigKey = String.valueOf(StrategyId);

        Map<String, String> awardConfigMap = repository.getRedisMapByKey(strategyConfigKey);
        if (awardConfigMap == null || awardConfigMap.isEmpty()) {
            // 无奖品配置，直接返回null
            log.info("redis中无奖品配置");
            return null;
        }

        // 结构：key=奖品ID，value=中奖概率（BigDecimal）
        Map<Integer, BigDecimal> awardRateMap = getIntegerBigDecimalMap(awardConfigMap);

        // 5. 概率分区算法核心逻辑
        // 5.1 计算总概率（校验是否为100%，兼容非100%场景）
        BigDecimal totalRate = awardRateMap.values().stream()
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        // 5.2 生成0~totalRate之间的随机数
        Random random = new Random();
        BigDecimal randomRate = BigDecimal.valueOf(random.nextDouble())
                .multiply(totalRate)
                .setScale(6, RoundingMode.HALF_UP);

        // 5.3 遍历概率区间，判断随机数落在哪个奖品区间
        BigDecimal currentRate = BigDecimal.ZERO;
        for (Map.Entry<Integer, BigDecimal> entry : awardRateMap.entrySet()) {
            Integer awardId = entry.getKey();
            BigDecimal rate = entry.getValue();

            currentRate = currentRate.add(rate);
            // 随机数 <= 当前累计概率，命中该奖品
            if (randomRate.compareTo(currentRate) <= 0) {
                return awardId;
            }
        }

        // 理论上不会走到这里（兜底返回第一个有效奖品）
        return awardRateMap.keySet().iterator().next();
    }

    @Override
    public Integer getRandomAwardId(Long strategyId) {
       return getRandomAwardId(strategyId,null);
    }




    private static Map<Integer, BigDecimal> getIntegerBigDecimalMap(Map<String, String> awardConfigMap) {
        Map<Integer, BigDecimal> awardRateMap = new HashMap<>();
        // 存储所有奖品ID（用于解析）
        Set<Integer> awardIdSet = new HashSet<>();

        for (Map.Entry<String, String> entry : awardConfigMap.entrySet()) {
            String field = entry.getKey();
            String value = entry.getValue();

            if (field.startsWith("award_") && field.endsWith("_rate")) {
                // 提取奖品ID：award_1001_rate → 1001
                String awardIdStr = field.replace("award_", "").replace("_rate", "");
                Integer awardId;
                try {
                    awardId = Integer.parseInt(awardIdStr);
                } catch (NumberFormatException e) {
                    // 格式异常，跳过该奖品
                    continue;
                }
                awardIdSet.add(awardId);

                // 解析中奖概率（BigDecimal，保留6位小数）
                BigDecimal awardRate;
                try {
                    awardRate = new BigDecimal(value).setScale(6, RoundingMode.HALF_UP);
                } catch (NumberFormatException e) {
                    continue;
                }

                // 概率<=0，跳过
                if (awardRate.compareTo(BigDecimal.ZERO) <= 0) {
                    continue;
                }

                awardRateMap.put(awardId, awardRate);
            }

        }
        return awardRateMap;
    }
}
