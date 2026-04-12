package com.sc.famplan.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sc.famplan.entity.User;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class UserControllerTest {
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void createUserAcceptsPasswordButDoesNotExposeIt() throws Exception {
        User user = objectMapper.readValue("""
                {
                  "name": "juan",
                  "email": "juan@example.com",
                  "password": "1234"
                }
                """, User.class);

        String json = objectMapper.writeValueAsString(user);

        assertEquals("juan", user.getName());
        assertEquals("juan@example.com", user.getEmail());
        assertEquals("1234", user.getPassword());
        assertFalse(json.contains("\"password\""));
    }
}
