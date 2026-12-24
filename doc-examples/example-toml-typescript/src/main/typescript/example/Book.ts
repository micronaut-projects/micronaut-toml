import { Serdeable } from "java:io.micronaut.serde.annotation";
import type { int } from "micronaut";

@Serdeable
export class Book {

    constructor(readonly title: string, readonly pages: int) {
    }
}
