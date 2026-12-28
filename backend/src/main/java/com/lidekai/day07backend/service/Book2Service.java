package com.lidekai.day07backend.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.lidekai.day07backend.common.PageResult;
import com.lidekai.day07backend.entity.Book;
import com.lidekai.day07backend.entity.BookStatusCount;
import com.lidekai.day07backend.exception.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class Book2Service {

    private final BookService bookService;

    public Book2Service(BookService bookService) {
        this.bookService = bookService;
    }

    public List<Book> list() {
        return bookService.list();
    }

    /**
     * 条件查询：名称、作者、状态、出版日期范围、创建时间范围。
     * 所有条件都是可选的，不传时等价于查询全部。
     */
    public PageResult<Book> search(String name,
                                   String author,
                                   Integer status,
                                   String publishDateStart,
                                   String publishDateEnd,
                                   String createTimeStart,
                                   String createTimeEnd,
                                   long page,
                                   long size) {
        long pageNum = page < 1 ? 1 : page;
        long pageSize = size < 1 ? 10 : Math.min(size, 100);
        LambdaQueryWrapper<Book> wrapper = Wrappers.lambdaQuery();

        if (StringUtils.hasText(name)) {
            wrapper.like(Book::getName, name.trim());
        }
        if (StringUtils.hasText(author)) {
            wrapper.like(Book::getAuthor, author.trim());
        }
        if (status != null) {
            wrapper.eq(Book::getStatus, status);
        }

        LocalDate publishStart = parseDate(publishDateStart);
        LocalDate publishEnd = parseDate(publishDateEnd);
        if (publishStart != null) {
            wrapper.ge(Book::getPublishDate, publishStart);
        }
        if (publishEnd != null) {
            wrapper.le(Book::getPublishDate, publishEnd);
        }

        LocalDateTime createStart = parseDateTime(createTimeStart, false);
        LocalDateTime createEnd = parseDateTime(createTimeEnd, true);
        if (createStart != null) {
            wrapper.ge(Book::getCreateTime, createStart);
        }
        if (createEnd != null) {
            wrapper.le(Book::getCreateTime, createEnd);
        }

        wrapper.orderByAsc(Book::getId);
        Page<Book> p = new Page<>(pageNum, pageSize);
        Page<Book> result = bookService.page(p, wrapper);
        return new PageResult<>(
                result.getRecords(),
                result.getTotal(),
                result.getCurrent(),
                result.getSize(),
                result.getPages()
        );
    }

    public Book get(Long id) {
        Book book = bookService.getById(id);
        if (book == null) {
            throw new BusinessException(404, "查无此书");
        }
        return book;
    }

    public Book add(Book book) {
        validate(book);
        book.setId(null);
        book.setName(book.getName().trim());
        book.setAuthor(book.getAuthor().trim());
        if (book.getStatus() == null) {
            book.setStatus(1);
        }
        if (book.getStock() == null) {
            book.setStock(0);
        }
        if (book.getIsDeleted() == null) {
            book.setIsDeleted(0);
        }
        bookService.save(book);
        return bookService.getById(book.getId());
    }

    public Book update(Long id, Book book) {
        Book existing = get(id);
        validate(book);
        existing.setName(book.getName().trim());
        existing.setAuthor(book.getAuthor().trim());
        existing.setPrice(book.getPrice());
        if (book.getIsbn() != null) {
            existing.setIsbn(book.getIsbn());
        }
        if (book.getPublisher() != null) {
            existing.setPublisher(book.getPublisher());
        }
        if (book.getPublishDate() != null) {
            existing.setPublishDate(book.getPublishDate());
        }
        if (book.getCategoryId() != null) {
            existing.setCategoryId(book.getCategoryId());
        }
        if (book.getStock() != null) {
            existing.setStock(book.getStock());
        }
        if (book.getStatus() != null) {
            existing.setStatus(book.getStatus());
        }
        bookService.updateById(existing);
        return get(id);
    }

    public boolean delete(Long id) {
        get(id);
        return bookService.removeById(id);
    }

    /**
     * 状态统计：按 status 分组统计未删除的图书数量。
     * 0 和 1 两种状态始终返回，即使数量为 0。
     */
    public List<BookStatusCount> statusCount() {
        QueryWrapper<Book> wrapper = new QueryWrapper<>();
        wrapper.select("status", "COUNT(*) AS count")
                .eq("is_deleted", 0)
                .groupBy("status")
                .orderByAsc("status");

        List<Map<String, Object>> rows = bookService.getBaseMapper().selectMaps(wrapper);
        Map<Integer, Long> counts = new LinkedHashMap<>();
        counts.put(0, 0L);
        counts.put(1, 0L);
        for (Map<String, Object> row : rows) {
            Object status = row.get("status");
            Object count = row.get("count");
            if (status != null && count != null) {
                counts.put(((Number) status).intValue(), ((Number) count).longValue());
            }
        }

        List<BookStatusCount> result = new ArrayList<>();
        counts.forEach((status, count) -> result.add(new BookStatusCount(status, count)));
        return result;
    }

    private void validate(Book book) {
        if (book == null) {
            throw new BusinessException(400, "请求内容不能为空");
        }
        if (book.getName() == null || book.getName().isBlank()) {
            throw new BusinessException(400, "书名不能为空");
        }
        if (book.getAuthor() == null || book.getAuthor().isBlank()) {
            throw new BusinessException(400, "作者不能为空");
        }
        if (book.getPrice() == null || book.getPrice().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(400, "价格必须大于 0");
        }
    }

    private LocalDate parseDate(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            String text = value.trim();
            if (text.length() > 10) {
                text = text.substring(0, 10);
            }
            return LocalDate.parse(text);
        } catch (DateTimeParseException ex) {
            throw new BusinessException(400, "出版日期格式应为 yyyy-MM-dd");
        }
    }

    private LocalDateTime parseDateTime(String value, boolean endOfDay) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            String text = value.trim().replace('T', ' ');
            if (text.length() == 10) {
                LocalDate date = LocalDate.parse(text);
                return endOfDay ? date.atTime(23, 59, 59) : date.atStartOfDay();
            }
            if (text.length() == 16) {
                text = text + ":00";
            }
            if (text.length() > 19) {
                text = text.substring(0, 19);
            }
            return LocalDateTime.parse(text, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        } catch (DateTimeParseException ex) {
            throw new BusinessException(400, "创建时间格式应为 yyyy-MM-dd HH:mm:ss");
        }
    }
}
