package uz.learn.k8s.demo.transactional.dto;

public record TransactionalDemoResult(String scenario, boolean persisted, String explanation) {
}
