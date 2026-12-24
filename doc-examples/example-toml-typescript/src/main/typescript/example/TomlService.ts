import { ObjectMapper } from "java:io.micronaut.serde";
import { Named, Singleton } from "java:jakarta.inject";

@Singleton
export class TomlService {

    constructor(@Named("toml") private readonly mapper: ObjectMapper) {
    }

    tomlMapper(): ObjectMapper {
        return this.mapper;
    }
}
