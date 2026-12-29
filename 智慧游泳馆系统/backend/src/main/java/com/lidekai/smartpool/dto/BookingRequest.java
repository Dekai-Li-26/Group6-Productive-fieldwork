package com.lidekai.smartpool.dto;

public record BookingRequest(
        Long poolId,
        String date,
        String slot
) {
}
