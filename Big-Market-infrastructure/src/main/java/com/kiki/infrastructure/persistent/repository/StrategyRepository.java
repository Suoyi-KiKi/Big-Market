package com.kiki.infrastructure.persistent.repository;

import com.kiki.domain.strategy.model.entity.StrategyAwardEntity;
import com.kiki.domain.strategy.repository.IStrategyRepository;
import com.kiki.infrastructure.persistent.dao.IStrategyAwardDao;
import com.kiki.infrastructure.persistent.po.StrategyAward;
import com.kiki.infrastructure.persistent.redis.IRedisService;
import com.kiki.types.common.Constants;
import org.springframework.stereotype.Repository;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Repository
public class StrategyRepository implements IStrategyRepository {

    @Resource
    private IStrategyAwardDao strategyAwardDao;
    @Resource
    private IRedisService redisService;


    @Override
    public List<StrategyAwardEntity> queryStrategyAwardList(Long strategyId) {
        String cacheKey = Constants.RedisKey.STRATEGY_AWARD_KEY + strategyId;

        List<StrategyAwardEntity> strategyAwardEntities =  redisService.getValue(cacheKey);

        if(strategyAwardEntities != null && !strategyAwardEntities.isEmpty()){
            return strategyAwardEntities;
        }

        //从库中读取数据
        List<StrategyAward> strategyAwards = strategyAwardDao.queryStrategyAwardListByStrategyId(strategyId);
        strategyAwardEntities = new ArrayList<>(strategyAwards.size()) ;

        for(StrategyAward strategyAward:strategyAwards){
            StrategyAwardEntity strategyAwardEntity = StrategyAwardEntity.builder()
                        .strategyId(strategyAward.getStrategyId())
                        .awardId(strategyAward.getAwardId())
                        .awardCount(strategyAward.getAwardCount())
                        .awardCountSurplus(strategyAward.getAwardCountSurplus())
                        .awardRate(strategyAward.getAwardRate())
                        .build();
            strategyAwardEntities.add(strategyAwardEntity);
        }

        //放入redis
        redisService.setValue(cacheKey,strategyAwardEntities);
        return strategyAwardEntities;
    }

    @Override
    public void storeRedisAddToMap(String key, String field, String value) {
        redisService.addToMap(key,field,value);
    }

    @Override
    public Map<String,String> getRedisMapByKey(String key) {
        return redisService.getMap(key);
    }


}
