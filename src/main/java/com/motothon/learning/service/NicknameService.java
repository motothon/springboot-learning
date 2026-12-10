package com.motothon.learning.service;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import com.motothon.learning.dto.NicknameRequest;
import com.motothon.learning.dto.NicknameResponse;
import com.motothon.learning.exception.NicknameTakenException;
import org.springframework.stereotype.Service;

@Service
public class NicknameService {

    private final Map<String, NicknameResponse> byName = new HashMap<>();
    private final Map<Long, NicknameResponse> byId = new HashMap<>();

    public synchronized NicknameResponse create(NicknameRequest request) {
        if (byName.containsKey(request.name())) {
            throw new NicknameTakenException(request.name());
        }
        NicknameResponse saved = new NicknameResponse(byId.size() + 1L, request.name(), request.rank());
        byName.put(saved.name(), saved);
        byId.put(saved.id(), saved);
        return saved;
    }

    public synchronized Optional<NicknameResponse> find(long id) {
        return Optional.ofNullable(byId.get(id));
    }
}
