package com.ossref.core.application.repo.classifier;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class ArchClassifier {

    private static final Set<String> MODULE_FILE_NAMES = Set.of(
            "service.py", "services.py",
            "models.py", "schemas.py",
            "views.py", "view.py",
            "router.py", "routers.py",
            "controller.py", "controllers.py",
            "api.py", "apis.py",
            "tasks.py", "handlers.py"
    );
    private static final int MODULAR_THRESHOLD = 3;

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
        if (isModular(treePaths)) return "modular";
        return "unknown";
    }

    private boolean anyDir(List<String> paths, String dirName) {
        return paths.stream().anyMatch(p -> p.contains("/" + dirName) || p.startsWith(dirName) || p.endsWith("/" + dirName.replaceAll("/$", "")));
    }

    private boolean featureSlicedSignal(List<String> paths) {
        return paths.stream().anyMatch(p -> p.matches(".*features/[^/]+/(ui|api|model|lib)/.*"));
    }

    /**
     * 같은 부모 디렉토리에 service.py / models.py / views.py 같은 모듈 파일이 반복적으로 등장하면 modular.
     * Netflix/dispatch, Django apps, FastAPI 멀티모듈 같은 modular monolith 패턴을 잡는다.
     * 임계값: 그런 부모 디렉토리가 {@value #MODULAR_THRESHOLD}개 이상.
     */
    private boolean isModular(List<String> paths) {
        Set<String> moduleParents = paths.stream()
                .filter(p -> {
                    int slash = p.lastIndexOf('/');
                    if (slash < 0) return false;
                    String fileName = p.substring(slash + 1);
                    return MODULE_FILE_NAMES.contains(fileName);
                })
                .map(p -> p.substring(0, p.lastIndexOf('/')))
                .collect(Collectors.toSet());
        return moduleParents.size() >= MODULAR_THRESHOLD;
    }
}
