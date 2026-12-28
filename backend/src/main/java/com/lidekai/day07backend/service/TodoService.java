package com.lidekai.day07backend.service;

import com.lidekai.day07backend.entity.Todo;
import com.lidekai.day07backend.exception.BusinessException;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 待办事项保存在后端进程内存中，刷新页面不会丢失，重启后端后恢复初始两条。
 */
@Service
public class TodoService {

    private static final int MAX_TITLE_LENGTH = 80;

    private final List<Todo> todos = new ArrayList<>();
    private final AtomicLong nextId = new AtomicLong(1);

    public TodoService() {
        todos.add(new Todo(nextId.getAndIncrement(), "核对本周课程安排", true));
        todos.add(new Todo(nextId.getAndIncrement(), "归还图书馆借书", false));
    }

    public synchronized List<Todo> list() {
        return new ArrayList<>(todos);
    }

    public synchronized Todo add(String title) {
        String checked = checkTitle(title);
        Todo todo = new Todo(nextId.getAndIncrement(), checked, false);
        todos.add(todo);
        return todo;
    }

    public synchronized Todo update(long id, String title, Boolean done) {
        String checked = checkTitle(title);
        if (done == null) {
            throw new BusinessException(400, "done 不能为空");
        }
        for (int i = 0; i < todos.size(); i++) {
            Todo old = todos.get(i);
            if (old.id() == id) {
                Todo updated = new Todo(id, checked, done);
                todos.set(i, updated);
                return updated;
            }
        }
        throw new BusinessException(404, "任务不存在");
    }

    public synchronized void delete(long id) {
        boolean removed = todos.removeIf(todo -> todo.id() == id);
        if (!removed) {
            throw new BusinessException(404, "任务不存在");
        }
    }

    private String checkTitle(String title) {
        if (title == null || title.isBlank()) {
            throw new BusinessException(400, "标题不能为空");
        }
        String trimmed = title.trim();
        if (trimmed.length() > MAX_TITLE_LENGTH) {
            throw new BusinessException(400, "标题最多 80 个字符");
        }
        return trimmed;
    }
}
