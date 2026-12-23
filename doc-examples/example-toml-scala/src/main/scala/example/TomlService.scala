package example

import io.micronaut.serde.ObjectMapper
import io.micronaut.serde.toml.TomlObjectMapper
import jakarta.inject.{Named, Singleton}

@Singleton
class TomlService(@Named(TomlObjectMapper.NAME) val tomlMapper: ObjectMapper)
