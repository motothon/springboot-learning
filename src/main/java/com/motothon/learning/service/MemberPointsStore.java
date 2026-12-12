package com.motothon.learning.service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

@Component
public class MemberPointsStore {

    private final Map<String, Integer> balances = new ConcurrentHashMap<>();

    public int get(String member) {
        return balances.getOrDefault(member, 0);
    }

    public int add(String member, int points) {
        return balances.merge(member, points, Integer::sum);
    }

    public void clear() {
        balances.clear();
    }
}
