package example

import io.micronaut.serde.ObjectMapper
import jakarta.inject.{Named, Singleton}

@Singleton
class TomlService(@Named("toml") val tomlMapper: ObjectMapper)
