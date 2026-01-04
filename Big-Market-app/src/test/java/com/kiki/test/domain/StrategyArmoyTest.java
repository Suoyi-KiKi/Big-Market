package com.kiki.test.domain;

import com.kiki.domain.strategy.service.armory.IStrategyArmory;
import lombok.extern.slf4j.Slf4j;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringRunner;

import javax.annotation.Resource;

@Slf4j
@RunWith(SpringRunner.class)
@SpringBootTest
public class StrategyArmoyTest {
    @Resource
    private IStrategyArmory strategyArmory;

    @Test
    public void StrategyArmoryTest(){
        strategyArmory.assembleLotteryStrategy(100001L);
        for(int i = 0;i<100;i++)
            System.out.println(strategyArmory.getRandomAwardId(100001L,"4000:102,103,104,105"));
    }
}
