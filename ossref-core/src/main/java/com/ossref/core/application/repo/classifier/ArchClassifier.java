package com.ossref.core.application.repo.classifier;

import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class ArchClassifier {

    public String classify(List<String> treePaths) {
        if (treePaths == null || treePaths.isEmpty()) return "unknown";

        boolean hasDomain = anyDir(treePaths, "domain/");
        boolean hasApplication = anyDir(treePaths, "application/");
        boolean hasInfrastructure = anyDir(treePaths, "infrastructure/");
        boolean hasAdapterIn = treePaths.stream().anyMatch(p -> p.contains("adapter/in/"));
        boolean hasAdapterOut = treePaths.stream().anyMatch(p -> p.contains("adapter/out/"));
        boolean hasPort = anyDir(treePaths, "port/") || treePaths.stream().anyMatch(p -> p.contains("application/port/"));
        boolean hasUsecase = anyDir(treePaths, "usecase/") || anyDir(treePaths, "usecases/");
        boolean hasEntity = anyDir(treePaths, "entity/") || anyDir(treePaths, "entities/");
        boolean hasController = anyDir(treePaths, "controller/") || anyDir(treePaths, "controllers/");
        boolean hasService = anyDir(treePaths, "service/") || anyDir(treePaths, "services/");
        boolean hasRepository = anyDir(treePaths, "repository/") || anyDir(treePaths, "repositories/");
        boolean hasFeatures = anyDir(treePaths, "features/");
        boolean hasModel = anyDir(treePaths, "model/") || anyDir(treePaths, "models/");
        boolean hasView = anyDir(treePaths, "view/") || anyDir(treePaths, "views/");

        if (hasAdapterIn && hasAdapterOut) return "hexagonal";
        if (hasPort && hasDomain && hasApplication) return "hexagonal";
        if (hasUsecase && hasEntity) return "clean";
        if (hasDomain && hasApplication && hasInfrastructure) return "clean";
        if (hasFeatures && featureSlicedSignal(treePaths)) return "feature-sliced";
        if (hasController && hasService && hasRepository) return "layered";
        if (hasModel && hasView && hasController) return "mvc";
        return "unknown";
    }

    private boolean anyDir(List<String> paths, String dirName) {
        return paths.stream().anyMatch(p -> p.contains("/" + dirName) || p.startsWith(dirName) || p.endsWith("/" + dirName.replaceAll("/$", "")));
    }

    private boolean featureSlicedSignal(List<String> paths) {
        return paths.stream().anyMatch(p -> p.matches(".*features/[^/]+/(ui|api|model|lib)/.*"));
    }
}
