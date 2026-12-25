import { ObjectMapper } from "java:io.micronaut.serde";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Inject, Named } from "java:jakarta.inject";
import { Assertions, Test } from "java:org.junit.jupiter.api";
import { Book } from "./Book";

@MicronautTest
export class BookTest {

    @Inject @Named("toml") private readonly tomlMapper!: ObjectMapper;

    @Test
    testWriteReadBook(): void {
        const result = this.tomlMapper.writeValueAsString(new Book("The Stand", 50));

        const book = this.tomlMapper.readValue(result, Book)!;
        Assertions.assertEquals("The Stand", book.title);
        Assertions.assertEquals(50, book.pages);
    }
}
