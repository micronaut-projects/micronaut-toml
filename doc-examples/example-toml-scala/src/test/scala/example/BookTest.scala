package example

import io.micronaut.serde.ObjectMapper
import io.micronaut.serde.toml.TomlObjectMapper
import io.micronaut.test.extensions.junit5.annotation.MicronautTest
import jakarta.inject.Named
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

@MicronautTest
class BookTest(@Named(TomlObjectMapper.NAME) tomlMapper: ObjectMapper):

  @Test
  def testWriteReadBook(): Unit =
    val result = tomlMapper.writeValueAsString(Book("The Stand", 50))

    val book = tomlMapper.readValue(result, classOf[Book])
    assertEquals(Book("The Stand", 50), book)
