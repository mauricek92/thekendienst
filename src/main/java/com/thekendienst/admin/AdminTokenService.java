package com.thekendienst.admin;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Service;

@Service
public class AdminTokenService {

    private final Set<String> activeTokens = ConcurrentHashMap.newKeySet();

    public String issue() {
        String token = UUID.randomUUID().toString();
        activeTokens.add(token);
        return token;
    }

    public boolean isValid(String token) {
        return token != null && activeTokens.contains(token);
    }

    public void revoke(String token) {
        if (token != null) {
            activeTokens.remove(token);
        }
    }

    public void clear() {
        activeTokens.clear();
    }
}
