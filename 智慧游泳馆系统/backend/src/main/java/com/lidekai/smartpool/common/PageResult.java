package com.lidekai.smartpool.common;

import java.util.List;

/**
 * 分页结果，业务模块可直接复用。
 */
public record PageResult<T>(List<T> records, long total, long current, long size, long pages) {
}
