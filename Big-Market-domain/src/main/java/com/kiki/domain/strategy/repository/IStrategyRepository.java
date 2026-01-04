package com.kiki.domain.strategy.repository;

//策略的仓储接口
//仓储层 负责去调数据库
//实现让 infrastructure 去做 依赖倒置

import com.kiki.domain.strategy.model.entity.StrategyAwardEntity;
import com.kiki.domain.strategy.model.entity.StrategyEntity;
import com.kiki.domain.strategy.model.entity.StrategyRuleEntity;

import java.util.List;
import java.util.Map;

public interface IStrategyRepository {
    //1. 根据提供的策略id 去数据库的策略表中查询奖品信息（包括策略ID、奖品ID、奖品总数、奖品剩余、奖品概率）
    List<StrategyAwardEntity> queryStrategyAwardList(Long strategyId);

    void storeRedisAddToMap(String key, String field, String value);

    Map<String,String> getRedisMapByKey(String key);

    StrategyEntity queryStrategyEntityByStrategyId(Long StrategyId);

    StrategyRuleEntity queryStrategyRule(Long strategyId, String ruleModel);

}
