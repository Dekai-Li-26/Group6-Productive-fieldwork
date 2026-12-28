package com.lidekai.day07backend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.lidekai.day07backend.entity.Book;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface BookMapper extends BaseMapper<Book> {
}
