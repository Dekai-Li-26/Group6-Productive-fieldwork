package com.lidekai.day07backend.service;

import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.lidekai.day07backend.entity.Book;
import com.lidekai.day07backend.mapper.BookMapper;
import org.springframework.stereotype.Service;

@Service
public class BookService extends ServiceImpl<BookMapper, Book> implements IBookService {
}
