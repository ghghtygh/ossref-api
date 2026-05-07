package com.ossref.core.application.repo.classifier;

import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class FrameworkClassifier {

    private static final Map<String, List<String>> SIGNATURES = new LinkedHashMap<>() {{
        put("spring",   List.of("org.springframework.boot", "spring-boot-starter", "spring-framework"));
        put("quarkus",  List.of("io.quarkus", "quarkus-bom"));
        put("micronaut", List.of("io.micronaut"));
        put("ktor",     List.of("io.ktor"));
        put("nestjs",   List.of("@nestjs/core", "@nestjs/common"));
        put("nextjs",   List.of("\"next\"", "next.config"));
        put("nuxt",     List.of("\"nuxt\"", "nuxt.config"));
        put("react",    List.of("\"react\":"));
        put("vue",      List.of("\"vue\":"));
        put("angular",  List.of("@angular/core"));
        put("svelte",   List.of("\"svelte\":"));
        put("express",  List.of("\"express\":"));
        put("fastify",  List.of("\"fastify\":"));
        put("hono",     List.of("\"hono\":"));
        put("fastapi",  List.of("fastapi"));
        put("django",   List.of("Django>=", "django>="));
        put("flask",    List.of("Flask>=", "flask>="));
        put("rails",    List.of("rails", "Gemfile"));
        put("gin",      List.of("github.com/gin-gonic/gin"));
        put("echo",     List.of("github.com/labstack/echo"));
        put("fiber",    List.of("github.com/gofiber/fiber"));
        put("axum",     List.of("axum ="));
        put("actix",    List.of("actix-web"));
        put("laravel",  List.of("laravel/framework"));
    }};

    public String classify(List<String> buildFileContents) {
        if (buildFileContents == null || buildFileContents.isEmpty()) return "unknown";

        String haystack = String.join("\n", buildFileContents).toLowerCase();
        for (Map.Entry<String, List<String>> entry : SIGNATURES.entrySet()) {
            for (String marker : entry.getValue()) {
                if (haystack.contains(marker.toLowerCase())) {
                    return entry.getKey();
                }
            }
        }
        return "unknown";
    }
}
