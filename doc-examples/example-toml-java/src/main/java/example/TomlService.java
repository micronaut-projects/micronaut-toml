package example;

import io.micronaut.serde.ObjectMapper;
import jakarta.inject.Named;
import jakarta.inject.Singleton;

@Singleton
final class TomlService {
    private final ObjectMapper tomlMapper;

    TomlService(@Named("toml") ObjectMapper tomlMapper) {
        this.tomlMapper = tomlMapper;
    }

    ObjectMapper tomlMapper() {
        return tomlMapper;
    }
}
