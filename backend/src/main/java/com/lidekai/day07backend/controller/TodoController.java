package com.lidekai.day07backend.controller;

import com.lidekai.day07backend.entity.Todo;
import com.lidekai.day07backend.service.TodoService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/todos")
public class TodoController {

    private final TodoService service;

    public TodoController(TodoService service) {
        this.service = service;
    }

    public record TodoForm(String title, Boolean done) {
    }

    @GetMapping
    public List<Todo> list() {
        return service.list();
    }

    @PostMapping
    public Todo add(@RequestBody TodoForm form) {
        if (form == null) {
            throw new com.lidekai.day07backend.exception.BusinessException(400, "请求内容不能为空");
        }
        return service.add(form.title());
    }

    @PutMapping("/{id}")
    public Todo update(@PathVariable("id") long id, @RequestBody TodoForm form) {
        if (form == null) {
            throw new com.lidekai.day07backend.exception.BusinessException(400, "请求内容不能为空");
        }
        return service.update(id, form.title(), form.done());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable("id") long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
