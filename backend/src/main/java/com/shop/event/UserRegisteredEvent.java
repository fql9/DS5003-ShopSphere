package com.shop.event;

public record UserRegisteredEvent(Long userId, String name, String email) {
}
