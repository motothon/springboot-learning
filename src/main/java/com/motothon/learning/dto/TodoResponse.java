package com.motothon.learning.dto;

import java.time.Instant;

import com.motothon.learning.entity.Todo;

public record TodoResponse(long id, String title, boolean done, Instant createdAt) {

    public static TodoResponse from(Todo todo) {
        return new TodoResponse(todo.getId(), todo.getTitle(), todo.isDone(), todo.getCreatedAt());
    }
}
