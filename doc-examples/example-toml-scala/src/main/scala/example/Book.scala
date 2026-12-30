package example

import io.micronaut.serde.annotation.Serdeable

@Serdeable
case class Book(title: String, pages: Int)
