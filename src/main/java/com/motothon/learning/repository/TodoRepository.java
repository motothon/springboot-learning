package com.motothon.learning.repository;

import java.util.List;

import com.motothon.learning.entity.Todo;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TodoRepository extends JpaRepository<Todo, Long> {

    List<Todo> findAllByOrderByIdAsc();
}
