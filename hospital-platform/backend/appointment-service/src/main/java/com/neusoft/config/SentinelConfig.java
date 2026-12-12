package com.neusoft.config;

import com.alibaba.csp.sentinel.slots.block.RuleConstant;
import com.alibaba.csp.sentinel.slots.block.flow.FlowRule;
import com.alibaba.csp.sentinel.slots.block.flow.FlowRuleManager;
import jakarta.annotation.PostConstruct;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.List;

@Configuration
public class SentinelConfig {

    @PostConstruct
    public void initFlowRules() {
        List<FlowRule> rules = new ArrayList<>();

        rules.add(buildRule("POST:/appointment-service/booking/book", 10));
        rules.add(buildRule("POST:/appointment-service/booking/walk-in", 5));
        rules.add(buildRule("PUT:/appointment-service/booking/cancel", 5));
        rules.add(buildRule("POST:/appointment-service/settlement/pay", 10));
        rules.add(buildRule("POST:/appointment-service/settlement/refund", 5));
        rules.add(buildRule("POST:/appointment-service/admin/schedule/create", 5));
        rules.add(buildRule("GET:/appointment-service/booking/list", 20));
        rules.add(buildRule("GET:/appointment-service/booking/appointment", 20));

        FlowRuleManager.loadRules(rules);
    }

    private FlowRule buildRule(String resource, int qps) {
        FlowRule rule = new FlowRule();
        rule.setResource(resource);
        rule.setGrade(RuleConstant.FLOW_GRADE_QPS);
        rule.setCount(qps);
        return rule;
    }
}
