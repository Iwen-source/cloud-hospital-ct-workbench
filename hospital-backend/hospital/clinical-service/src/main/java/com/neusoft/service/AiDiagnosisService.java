package com.neusoft.service;

import com.neusoft.dto.AiDiagnosisRequest;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class AiDiagnosisService {
    
    /**
     * 获取AI诊断建议
     */
    public Map<String, Object> getDiagnosisSuggestion(AiDiagnosisRequest request) {
        // TODO: 需要调用AI服务获取真实的诊断建议
        // 这里返回模拟数据
        
        List<String> suggestions = new ArrayList<>();
        suggestions.add("可能诊断为：上呼吸道感染");
        suggestions.add("建议进一步检查：血常规、胸部X光");
        suggestions.add("推荐治疗方案：休息、多饮水、对症治疗");
        
        Map<String, Object> result = new HashMap<>();
        result.put("suggestions", suggestions);
        
        return result;
    }
}



