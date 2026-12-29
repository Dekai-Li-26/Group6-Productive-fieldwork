package com.lidekai.smartpool.controller;

import com.lidekai.smartpool.common.PageResult;
import com.lidekai.smartpool.common.Result;
import com.lidekai.smartpool.dto.CleaningTaskRequest;
import com.lidekai.smartpool.dto.CleaningTaskView;
import com.lidekai.smartpool.security.AdminOnly;
import com.lidekai.smartpool.service.CleaningTaskService;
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

@AdminOnly
@RestController
@RequestMapping("/api/cleaning-tasks")
public class CleaningTaskController {

    private final CleaningTaskService cleaningTaskService;

    public CleaningTaskController(CleaningTaskService cleaningTaskService) {
        this.cleaningTaskService = cleaningTaskService;
    }

    @GetMapping
    public Result<PageResult<CleaningTaskView>> list(
            @RequestParam(value = "poolId", required = false) Long poolId,
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "page", defaultValue = "1") long page,
            @RequestParam(value = "size", defaultValue = "10") long size) {
        return Result.ok(cleaningTaskService.list(poolId, status, page, size));
    }

    @GetMapping("/pending")
    public Result<List<CleaningTaskView>> pending(
            @RequestParam(value = "poolId", required = false) Long poolId) {
        return Result.ok(cleaningTaskService.pending(poolId));
    }

    @PostMapping
    public Result<CleaningTaskView> create(@RequestBody CleaningTaskRequest request) {
        return Result.ok(cleaningTaskService.create(request));
    }

    @PutMapping("/{id}")
    public Result<CleaningTaskView> update(@PathVariable("id") long id,
                                           @RequestBody CleaningTaskRequest request) {
        return Result.ok(cleaningTaskService.update(id, request));
    }

    @PutMapping("/{id}/complete")
    public Result<CleaningTaskView> complete(@PathVariable("id") long id) {
        return Result.ok(cleaningTaskService.complete(id));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable("id") long id) {
        cleaningTaskService.delete(id);
        return Result.ok();
    }
}
