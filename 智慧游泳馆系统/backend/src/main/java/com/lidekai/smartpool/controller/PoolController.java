package com.lidekai.smartpool.controller;

import com.lidekai.smartpool.common.Result;
import com.lidekai.smartpool.dto.PoolAvailability;
import com.lidekai.smartpool.dto.PoolLightRequest;
import com.lidekai.smartpool.entity.Pool;
import com.lidekai.smartpool.security.AdminOnly;
import com.lidekai.smartpool.service.BookingService;
import com.lidekai.smartpool.service.PoolService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/pools")
public class PoolController {

    private final PoolService poolService;
    private final BookingService bookingService;

    public PoolController(PoolService poolService, BookingService bookingService) {
        this.poolService = poolService;
        this.bookingService = bookingService;
    }

    @GetMapping
    public List<Pool> list() {
        return poolService.list();
    }

    @GetMapping("/availability")
    public List<PoolAvailability> availabilityAll(@RequestParam("date") String date,
                                                  @RequestParam("slot") String slot) {
        return bookingService.availabilityAll(date, slot);
    }

    @GetMapping("/{id}/availability")
    public PoolAvailability availability(@PathVariable("id") long id,
                                         @RequestParam("date") String date,
                                         @RequestParam("slot") String slot) {
        return bookingService.availability(id, date, slot);
    }

    @AdminOnly
    @PutMapping("/{id}/light")
    public Result<Pool> setLight(@PathVariable("id") long id,
                                 @RequestBody(required = false) PoolLightRequest request) {
        return Result.ok(poolService.setLight(id, request == null ? null : request.lightOn()));
    }
}
