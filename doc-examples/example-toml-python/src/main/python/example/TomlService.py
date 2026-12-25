from typing import Annotated

from jakarta.inject import Named, Singleton
from micronaut.serde import ObjectMapper


@Singleton
class TomlService:

    def __init__(self, toml_mapper: Annotated[ObjectMapper, Named("toml")]):
        self._toml_mapper = toml_mapper

    def toml_mapper(self) -> ObjectMapper:
        return self._toml_mapper
