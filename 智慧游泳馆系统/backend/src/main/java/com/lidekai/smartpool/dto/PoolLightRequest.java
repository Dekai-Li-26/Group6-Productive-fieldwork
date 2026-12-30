package com.lidekai.smartpool.dto;

/**
 * 切换泳池灯源状态的请求体。
 */
public record PoolLightRequest(Boolean lightOn) {
}
