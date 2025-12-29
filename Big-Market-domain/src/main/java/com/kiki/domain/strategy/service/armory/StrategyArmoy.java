package com.kiki.domain.strategy.service.armory;

import com.kiki.domain.strategy.model.entity.StrategyAwardEntity;
import com.kiki.domain.strategy.repository.IStrategyRepository;
import com.kiki.types.common.Constants;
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
        //1. 根据提供的策略id 去数据库的策略表中查询奖品信息（包括策略ID、奖品ID、奖品总数、奖品剩余、奖品概率）
        List<StrategyAwardEntity> strategyAwardEntities = repository.queryStrategyAwardList(strategyId);

        if(strategyAwardEntities != null && strategyAwardEntities.isEmpty()) {
            log.warn("未查询到该策略ID下的奖品信息");
            return;
        }

        String strategyAwardKey = Constants.RedisKey.AWARD_KEY + strategyId;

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
    public Integer getRandomAwardId(Long strategyId) {
        // 1. 获取策略下的奖品配置
        String strategyConfigKey =Constants.RedisKey.AWARD_KEY + strategyId;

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
