package com.motothon.learning.service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

import com.motothon.learning.dto.TodoResponse;
import com.motothon.learning.dto.TodoSummary;
import com.motothon.learning.entity.Todo;
import com.motothon.learning.repository.TodoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class TodoService {

    private final TodoRepository todos;

    public TodoService(TodoRepository todos) {
        this.todos = todos;
    }

    public List<TodoResponse> list() {
        return todos.findAllByOrderByIdAsc().stream()
                .map(TodoResponse::from)
                .toList();
    }

    public Optional<TodoResponse> find(long id) {
        return todos.findById(id).map(TodoResponse::from);
    }

    public TodoSummary summarize() {
        List<Todo> all = todos.findAllByOrderByIdAsc();
        long done = all.stream().filter(Todo::isDone).count();
        long open = all.stream().filter(todo -> !todo.isDone()).count();
        long total = done + open;
        return new TodoSummary(total, done, open);
    }

    public TodoResponse create(String rawTitle) {
        Todo saved = todos.save(new Todo(title(rawTitle), Instant.now().truncatedTo(ChronoUnit.MICROS)));
        return TodoResponse.from(saved);
    }

    public Optional<TodoResponse> rename(long id, String rawTitle) {
        return todos.findById(id).map(todo -> {
            todo.rename(title(rawTitle));
            return TodoResponse.from(todo);
        });
    }

    public Optional<TodoResponse> markDone(long id) {
        return todos.findById(id).map(todo -> {
            todo.markDone();
            return TodoResponse.from(todo);
        });
    }

    public Optional<TodoResponse> markNotDone(long id) {
        return todos.findById(id).map(todo -> {
            todo.markNotDone();
            return TodoResponse.from(todo);
        });
    }

    public boolean delete(long id) {
        if (!todos.existsById(id)) {
            return false;
        }
        todos.deleteById(id);
        return true;
    }

    private static String title(String raw) {
        if (raw == null || raw.isBlank() || raw.length() > 100) {
            throw new IllegalArgumentException("title は1文字以上100文字以下です");
        }
        return raw;
    }
}
