package io.github.mcakardev.rediboard.service.impl;

import io.github.mcakardev.rediboard.exception.SavedViewNotFoundException;
import io.github.mcakardev.rediboard.model.domain.CreateSavedViewCommand;
import io.github.mcakardev.rediboard.model.domain.SavedView;
import io.github.mcakardev.rediboard.repository.SavedViewRepository;
import io.github.mcakardev.rediboard.service.InstanceService;
import io.github.mcakardev.rediboard.service.ViewService;
import io.github.mcakardev.rediboard.util.SlugUtils;
import java.util.Objects;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Service
@RequiredArgsConstructor
public class ViewServiceImpl implements ViewService {

    public static final long MAX_SAVED_VIEWS = 200L;

    private static final String COMMAND_NULL_MESSAGE = "command must not be null";
    private static final String BLANK_VIEW_ID_MESSAGE = "Saved view ID must not be blank";
    private static final String MAX_VIEWS_EXCEEDED_TEMPLATE =
            "Maximum limit of %d saved views reached";
    private static final String ID_DELIMITER = "-";
    private static final int MAX_SLUG_PREFIX_LENGTH = 64;
    private static final int SHORT_UUID_LENGTH = 8;

    private final SavedViewRepository savedViewRepository;
    private final InstanceService instanceService;

    @Override
    public Flux<SavedView> listViews() {
        return savedViewRepository.findAll();
    }

    @Override
    public Mono<SavedView> createView(CreateSavedViewCommand command) {
        Objects.requireNonNull(command, COMMAND_NULL_MESSAGE);
        return Mono.defer(() -> {
            instanceService.resolveTarget(command.instanceId(), command.database());
            return savedViewRepository
                    .count()
                    .flatMap(existingCount -> {
                        if (existingCount >= MAX_SAVED_VIEWS) {
                            return Mono.error(new IllegalArgumentException(
                                    MAX_VIEWS_EXCEEDED_TEMPLATE.formatted(MAX_SAVED_VIEWS)));
                        }
                        String id = generateViewId(command.name());
                        SavedView savedView = SavedView.builder()
                                .id(id)
                                .name(command.name())
                                .instanceId(command.instanceId())
                                .database(command.database())
                                .pattern(command.pattern())
                                .excludePattern(command.excludePattern())
                                .type(command.type())
                                .columns(command.columns())
                                .build();
                        return savedViewRepository.save(savedView);
                    });
        });
    }

    @Override
    public Mono<Void> deleteView(String viewId) {
        if (StringUtils.isBlank(viewId)) {
            return Mono.error(new IllegalArgumentException(BLANK_VIEW_ID_MESSAGE));
        }
        String normalizedId = viewId.trim();
        return savedViewRepository
                .deleteById(normalizedId)
                .flatMap(deleted -> Boolean.TRUE.equals(deleted)
                        ? Mono.empty()
                        : Mono.error(new SavedViewNotFoundException(normalizedId)));
    }

    static String generateViewId(String name) {
        String baseSlug = StringUtils.truncate(SlugUtils.slugify(name), MAX_SLUG_PREFIX_LENGTH);
        String uniqueSuffix = UUID.randomUUID().toString().substring(0, SHORT_UUID_LENGTH);
        return baseSlug + ID_DELIMITER + uniqueSuffix;
    }
}
