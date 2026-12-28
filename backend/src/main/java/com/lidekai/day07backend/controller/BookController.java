package com.lidekai.day07backend.controller;

import com.lidekai.day07backend.common.PageResult;
import com.lidekai.day07backend.common.Result;
import com.lidekai.day07backend.entity.Book;
import com.lidekai.day07backend.entity.BookStatusCount;
import com.lidekai.day07backend.service.Book2Service;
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
@RequestMapping({"/api/books", "/book"})
public class BookController {

    private final Book2Service service;

    public BookController(Book2Service service) {
        this.service = service;
    }

    /**
     * 分页条件查询图书：名称、作者、状态、出版日期范围、创建时间范围。
     */
    @GetMapping({"", "/list", "/search"})
    public Result<PageResult<Book>> list(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "5") long size,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String author,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) String publishDateStart,
            @RequestParam(required = false) String publishDateEnd,
            @RequestParam(required = false) String createTimeStart,
            @RequestParam(required = false) String createTimeEnd) {
        return Result.ok(service.search(
                name,
                author,
                status,
                publishDateStart,
                publishDateEnd,
                createTimeStart,
                createTimeEnd,
                page,
                size
        ));
    }

    @GetMapping({"/status-count", "/statistics/status", "/statusCount"})
    public Result<List<BookStatusCount>> statusCount() {
        return Result.ok(service.statusCount());
    }

    @GetMapping("/{id}")
    public Result<Book> get(@PathVariable("id") Long id) {
        return Result.ok(service.get(id));
    }

    @PostMapping
    public Result<Book> add(@RequestBody Book book) {
        return Result.ok(service.add(book));
    }

    @PutMapping("/{id}")
    public Result<Book> update(@PathVariable("id") Long id, @RequestBody Book book) {
        return Result.ok(service.update(id, book));
    }

    @DeleteMapping("/{id}")
    public Result<Boolean> delete(@PathVariable("id") Long id) {
        return Result.ok(service.delete(id));
    }
}
