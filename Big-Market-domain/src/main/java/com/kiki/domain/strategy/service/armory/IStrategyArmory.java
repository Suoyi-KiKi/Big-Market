package com.kiki.domain.strategy.service.armory;

//策略装配

public interface IStrategyArmory {

    //装配策略
    void assembleLotteryStrategy(Long strategyId);

    //根据策略ID返回一个奖品ID
    Integer getRandomAwardId(Long StrategyId);

    Integer getRandomAwardId(Long StrategyId,String weight);
}
