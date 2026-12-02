package uz.learn.k8s.demo.caching.dto;

import java.util.UUID;

public record SeedProductResult(UUID id, String category) {
}
