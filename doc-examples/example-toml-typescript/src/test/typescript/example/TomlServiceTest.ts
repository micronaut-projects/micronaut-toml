import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Inject } from "java:jakarta.inject";
import { Assertions, Test } from "java:org.junit.jupiter.api";
import { Book } from "./Book";
import { TomlService } from "./TomlService";

@MicronautTest
export class TomlServiceTest {

    @Inject private readonly tomlService!: TomlService;

    @Test
    itHasTheTomlMapper(): void {
        const toml = this.tomlService.tomlMapper().writeValueAsString(new Book("The Stand", 50));
        Assertions.assertTrue(/^title\s*=\s*['"]The Stand['"]/m.test(toml), toml);
    }
}
