package example

import io.micronaut.serde.ObjectMapper
import jakarta.inject.Named
import jakarta.inject.Singleton

@Singleton
class TomlService(@Named("toml") private val tomlMapper: ObjectMapper) {

    fun tomlMapper(): ObjectMapper = tomlMapper
}
