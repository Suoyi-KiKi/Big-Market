package com.kiki.test.infrastructure;

import com.alibaba.fastjson.JSON;
import com.kiki.infrastructure.persistent.dao.IAwardDao;
import com.kiki.infrastructure.persistent.dao.IStrategyDao;
import com.kiki.infrastructure.persistent.po.Award;
import com.kiki.infrastructure.persistent.po.Strategy;
import lombok.extern.slf4j.Slf4j;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringRunner;

import javax.annotation.Resource;
import java.util.List;

@Slf4j
@RunWith(SpringRunner.class)
@SpringBootTest

public class IAwardDaoTest {
    @Resource
    private IAwardDao awardDao;

    @Resource
    private IStrategyDao strategyDao;
    @Test
    public void test_queryAwardList() {
        List<Award> awards = awardDao.queryAwardList();
        log.info("测试结果：{}", JSON.toJSONString(awards));

        Strategy strategy = strategyDao.queryStrategyByStrategyId(100001L);

        log.info(JSON.toJSONString(strategy));

    }

}
