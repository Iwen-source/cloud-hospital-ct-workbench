package com.neusoft.controller;

import com.neusoft.common.Result;
import com.neusoft.dto.DrugItemRequest;
import com.neusoft.entity.DrugItem;
import com.neusoft.service.DrugItemService;
import com.neusoft.vo.DrugStockVO;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/clinical-service")
public class AdminDrugController {
    
    @Autowired
    private DrugItemService drugItemService;
    
    /**
     * 查询药品库存
     */
    @GetMapping("/drug-stocks/query")
    public Result<List<DrugStockVO>> listDrugStocks() {
        List<DrugStockVO> drugs = drugItemService.listDrugStocksVO();
        return Result.success(drugs);
    }
    
    /**
     * 管理药品库存（更新）
     */
    @PostMapping("/drug-stocks/update")
    public Result<Void> updateDrugStock(@Valid @RequestBody DrugItemRequest request) {
        drugItemService.updateDrugStock(request);
        return Result.success();
    }
    
    /**
     * 添加药品
     */
    @PostMapping("/admin/drug")
    public Result<Void> addDrug(@Valid @RequestBody DrugItemRequest request) {
        drugItemService.addDrug(request);
        return Result.success();
    }
    
    /**
     * 删除药品
     */
    @DeleteMapping("/drug/{drugId}")
    public Result<Void> deleteDrug(@PathVariable("drugId") Long drugId) {
        drugItemService.deleteDrug(drugId);
        return Result.success();
    }
}
