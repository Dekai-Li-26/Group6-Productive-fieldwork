package com.lidekai.smartpool.controller;

import com.lidekai.smartpool.common.PageResult;
import com.lidekai.smartpool.dto.StaffBrief;
import com.lidekai.smartpool.dto.StaffRequest;
import com.lidekai.smartpool.dto.StaffView;
import com.lidekai.smartpool.security.AdminOnly;
import com.lidekai.smartpool.service.StaffService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/staff")
public class StaffController {

    private final StaffService staffService;

    public StaffController(StaffService staffService) {
        this.staffService = staffService;
    }

    @AdminOnly
    @GetMapping
    public PageResult<StaffView> list(@RequestParam(value = "keyword", required = false) String keyword,
                                      @RequestParam(value = "staffType", required = false) String staffType,
                                      @RequestParam(value = "onDuty", required = false) Integer onDuty,
                                      @RequestParam(value = "poolId", required = false) Long poolId,
                                      @RequestParam(value = "page", defaultValue = "1") long page,
                                      @RequestParam(value = "size", defaultValue = "10") long size) {
        return staffService.list(keyword, staffType, onDuty, poolId, page, size);
    }

    @GetMapping("/on-duty")
    public List<StaffBrief> onDuty(@RequestParam(value = "poolId", required = false) Long poolId) {
        return staffService.onDuty(poolId);
    }

    @AdminOnly
    @PostMapping
    public StaffView create(@RequestBody StaffRequest request) {
        return staffService.create(request);
    }

    @AdminOnly
    @PutMapping("/{id}")
    public StaffView update(@PathVariable("id") long id, @RequestBody StaffRequest request) {
        return staffService.update(id, request);
    }

    @AdminOnly
    @DeleteMapping("/{id}")
    public void delete(@PathVariable("id") long id) {
        staffService.delete(id);
    }
}
