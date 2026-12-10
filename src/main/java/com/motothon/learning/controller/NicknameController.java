package com.motothon.learning.controller;

import java.net.URI;

import com.motothon.learning.dto.NicknameRequest;
import com.motothon.learning.dto.NicknameResponse;
import com.motothon.learning.service.NicknameService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class NicknameController {

    private final NicknameService nicknames;

    public NicknameController(NicknameService nicknames) {
        this.nicknames = nicknames;
    }

    @PostMapping("/api/nicknames")
    public ResponseEntity<NicknameResponse> create(@Valid @RequestBody NicknameRequest request) {
        NicknameResponse saved = nicknames.create(request);
        URI location = URI.create("/api/nicknames/" + saved.id());
        return ResponseEntity.created(location).body(saved);
    }

    @GetMapping("/api/nicknames/{id}")
    public NicknameResponse nickname(@PathVariable long id) {
        return nicknames.find(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "id " + id + " はありません"));
    }
}
