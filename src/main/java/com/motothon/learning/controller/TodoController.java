package com.motothon.learning.controller;

import java.net.URI;
import java.util.List;
import java.util.function.Supplier;

import com.motothon.learning.dto.TodoResponse;
import com.motothon.learning.dto.TodoSummary;
import com.motothon.learning.dto.TodoWrite;
import com.motothon.learning.service.TodoService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class TodoController {

    private final TodoService todos;

    public TodoController(TodoService todos) {
        this.todos = todos;
    }

    @GetMapping("/api/todos")
    public List<TodoResponse> list() {
        return todos.list();
    }

    @GetMapping("/api/todos/summary")
    public TodoSummary summary() {
        return todos.summarize();
    }

    @GetMapping("/api/todos/{id}")
    public TodoResponse get(@PathVariable long id) {
        return todos.find(id).orElseThrow(TodoController::notFound);
    }

    @PostMapping("/api/todos")
    public ResponseEntity<TodoResponse> create(@RequestBody TodoWrite body) {
        TodoResponse created = checked(() -> todos.create(titleOf(body)));
        return ResponseEntity.created(URI.create("/api/todos/" + created.id())).body(created);
    }

    @PutMapping("/api/todos/{id}")
    public TodoResponse rename(@PathVariable long id, @RequestBody TodoWrite body) {
        return checked(() -> todos.rename(id, titleOf(body)).orElseThrow(TodoController::notFound));
    }

    @PutMapping("/api/todos/{id}/done")
    public TodoResponse markDone(@PathVariable long id) {
        return todos.markDone(id).orElseThrow(TodoController::notFound);
    }

    @DeleteMapping("/api/todos/{id}/done")
    public TodoResponse markNotDone(@PathVariable long id) {
        return todos.markNotDone(id).orElseThrow(TodoController::notFound);
    }

    @DeleteMapping("/api/todos/{id}")
    public ResponseEntity<Void> delete(@PathVariable long id) {
        if (!todos.delete(id)) {
            throw notFound();
        }
        return ResponseEntity.noContent().build();
    }

    private static <T> T checked(Supplier<T> call) {
        try {
            return call.get();
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
        }
    }

    private static String titleOf(TodoWrite body) {
        return body == null ? null : body.title();
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
}
