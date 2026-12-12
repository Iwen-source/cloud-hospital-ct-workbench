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

        rules.add(buildRule("POST:/auth-service/patient/login", 10));
        rules.add(buildRule("POST:/auth-service/patient/register", 5));
        rules.add(buildRule("POST:/auth-service/doctor/login", 10));
        rules.add(buildRule("POST:/auth-service/doctor/register", 5));
        rules.add(buildRule("POST:/auth-service/admin/login", 5));
        rules.add(buildRule("POST:/auth-service/cashier/login", 5));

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
