package io.micronaut.serde.toml

import io.micronaut.context.ApplicationContext
import io.micronaut.core.beans.BeanIntrospection
import io.micronaut.core.type.Argument
import io.micronaut.json.tree.JsonNode
import io.micronaut.serde.SerdeIntrospections
import io.micronaut.serde.annotation.Serdeable
import io.micronaut.serde.config.DeserializationConfiguration
import io.micronaut.serde.config.SerdeConfiguration
import io.micronaut.serde.exceptions.SerdeException
import io.micronaut.serde.toml.fixture.Book
import io.micronaut.serde.toml.fixture.BookList
import io.micronaut.serde.toml.fixture.ComplexField
import io.micronaut.serde.toml.fixture.FiveMinuteUser
import io.micronaut.serde.toml.fixture.Point
import io.micronaut.serde.toml.fixture.PointWrapper
import jakarta.inject.Inject
import jakarta.inject.Named
import io.micronaut.test.extensions.spock.annotation.MicronautTest
import io.micronaut.test.support.TestPropertyProvider

import java.nio.charset.StandardCharsets

@MicronautTest
class TomlObjectMapperSpec extends AbstractMicronautTomlSerdeSpec implements TestPropertyProvider {

    @Inject
    @Named("toml")
    TomlObjectMapper tomlMapper

    @Inject
    SerdeIntrospections serdeIntrospections

    @Override
    Map<String, String> getProperties() {
        [
                "micronaut.serde.write-binary-as-array": "false"
        ]
    }

    void "writeValueToTree serializes a pojo completely"() {
        given:
        def author = new Book.Author("Ada")
        def book = new Book("Micronaut in Action", 320, author)

        when:
        JsonNode tree = tomlMapper.writeValueToTree(book)

        then:
        tree.get("title").stringValue == "Micronaut in Action"
        tree.get("pages").intValue == 320
        tree.get("author").get("name").stringValue == "Ada"
    }

    void "readValueFromTree deserializes a pojo completely"() {
        given:
        JsonNode tree = JsonNode.createObjectNode([
                title : JsonNode.createStringNode("Micronaut in Action"),
                pages : JsonNode.createNumberNode(320),
                author: JsonNode.createObjectNode([
                        name: JsonNode.createStringNode("Ada")
                ])
        ])

        when:
        Book book = tomlMapper.readValueFromTree(tree, Argument.of(Book))

        then:
        book.title == "Micronaut in Action"
        book.pages == 320
        book.author != null
        book.author.name == "Ada"
    }

    void "tree conversion stays consistent with toml text conversion"() {
        given:
        def first = new Book("Micronaut in Action", 320, new Book.Author("Ada"))
        def second = new Book("TOML in Action", 280, new Book.Author("Bob"))
        def books = new BookList()
        books.books = [first, second]

        when:
        JsonNode tree = tomlMapper.writeValueToTree(books)
        BookList fromTree = tomlMapper.readValueFromTree(tree, Argument.of(BookList))
        BookList fromToml = tomlMapper.readValue(tomlMapper.writeValueAsString(books), Argument.of(BookList))

        then:
        fromTree.books*.title == fromToml.books*.title
        fromTree.books*.pages == fromToml.books*.pages
        fromTree.books*.author*.name == fromToml.books*.author*.name
    }

    void "writeValueToTree uses serde tree for byte arrays"() {
        given:
        def user = new FiveMinuteUser("Bob", "Palmer",
                FiveMinuteUser.Gender.MALE, true, [1, 2, 3, 4] as byte[])

        when:
        JsonNode tree = tomlMapper.writeValueToTree(user)
        FiveMinuteUser fromTree = tomlMapper.readValueFromTree(tree, Argument.of(FiveMinuteUser))

        then:
        tree.get("userImage").stringValue == "AQIDBA=="
        fromTree == user
    }

    void "null reference fields are omitted from toml text and remain readable as absent values"() {
        given:
        def bean = new ComplexField()
        def expected = ""

        when:
        def stringResult = tomlMapper.writeValueAsString(bean)
        def bytesResult = tomlMapper.writeValueAsBytes(bean)
        JsonNode tree = tomlMapper.writeValueToTree(bean)
        ComplexField fromString = tomlMapper.readValue(stringResult, Argument.of(ComplexField))
        ComplexField fromBytes = tomlMapper.readValue(bytesResult, Argument.of(ComplexField))
        ComplexField fromTree = tomlMapper.readValueFromTree(tree, Argument.of(ComplexField))

        then:
        stringResult == expected
        bytesResult == expected.bytes
        tree.get("foo") == null
        fromString.foo == null
        fromBytes.foo == null
        fromTree.foo == null
    }

    void "writeValue OutputStream preserves nested dotted output exactly like writeValueAsString"() {
        given:
        def wrapper = new PointWrapper(new Point(19, 72))
        def expected = "[point]\nx = 19\ny = 72\n"
        def output = new ByteArrayOutputStream()

        when:
        tomlMapper.writeValue(output, wrapper)
        def outputText = output.toString(StandardCharsets.UTF_8)

        then:
        output.toByteArray() == expected.bytes
        outputText == expected
        tomlMapper.writeValueAsString(wrapper) == expected
    }

    void "public mapper writes jackson compatible scalar and structural toml deterministically"() {
        expect:
        tomlMapper.writeValueAsString(value) == expected
        tomlMapper.writeValueAsBytes(value) == expected.getBytes(StandardCharsets.UTF_8)

        where:
        value                        | expected
        [abc: 123]                   | "abc = 123\n"
        [abc: true]                  | "abc = true\n"
        [abc: 1.23d]                 | "abc = 1.23\n"
        [abc: [:]]                   | "[abc]\n"
        [abc: []]                    | "abc = []\n"
        [abc: [1, [foo: 1, bar: 2]]] | "abc = [1, {foo = 1, bar = 2}]\n"
        ["foo bar": 123]             | "'foo bar' = 123\n"
    }

    void "public mapper writes jackson compatible quoted string variants deterministically"() {
        expect:
        tomlMapper.writeValueAsString([abc: input]) == expected
        tomlMapper.writeValueAsBytes([abc: input]) == expected.getBytes(StandardCharsets.UTF_8)

        where:
        input    | expected
        "foo"    | "abc = 'foo'\n"
        "foo'"   | "abc = \"foo'\"\n"
        'foo"'   | "abc = 'foo\"'\n"
        'foo"\'' | "abc = \"foo\\\"'\"\n"
        "foo\u0001" | "abc = \"foo\\u0001\"\n"
        "foo\b"  | "abc = \"foo\\b\"\n"
    }

    void "public mapper writes jackson compatible base64 text for binary values"() {
        given:
        def user = new FiveMinuteUser("Bob", "Palmer", FiveMinuteUser.Gender.MALE, true, [1, 2, 3, 4] as byte[])
        def expected = """firstName = 'Bob'
lastName = 'Palmer'
gender = 'MALE'
verified = true
userImage = 'AQIDBA=='
"""

        expect:
        tomlMapper.writeValueAsString(user) == expected
        tomlMapper.writeValueAsBytes(user) == expected.getBytes(StandardCharsets.UTF_8)
    }

    void "FiveMinuteUser toml trees use serde tree"() {
        given:
        def user = new FiveMinuteUser("Bob", "Palmer", FiveMinuteUser.Gender.MALE, true, [1, 2, 3, 4] as byte[])

        when:
        JsonNode tomlTree = tomlMapper.writeValueToTree(user)
        def tomlTextTree  = tomlMapper.readValueFromTree(tomlTree, Argument.of(Map))
        JsonNode expectedTree = JsonNode.createObjectNode([
                firstName: JsonNode.createStringNode(user.firstName),
                lastName : JsonNode.createStringNode(user.lastName),
                gender   : JsonNode.createStringNode(user.gender.name()),
                verified : JsonNode.createBooleanNode(user.verified),
                userImage: JsonNode.createStringNode("AQIDBA==")
        ])

        then:
        tomlTree == expectedTree
        tomlTextTree == [firstName: user.firstName, lastName: user.lastName,
                         gender: user.gender.name(), verified: user.verified, userImage: "AQIDBA=="]
    }

    void "null boxed scalar and enum fields are omitted and read back as absent values"() {
        given:
        def bean = new ScalarBean()

        when:
        def toml = tomlMapper.writeValueAsString(bean)
        def decoded = tomlMapper.readValue(toml, Argument.of(ScalarBean))

        then:
        toml == "a = 0\n"
        decoded.a == 0
        decoded.count == null
        decoded.flag == null
        decoded.day == null
    }

    @Serdeable
    static class ScalarBean {
        int a
        Integer count
        Boolean flag
        java.time.DayOfWeek day
    }

    void "empty string fields follow serde non-empty inclusion defaults"() {
        given:
        def bean = new ExcludedBean()
        bean.text = ""

        when:
        def toml = tomlMapper.writeValueAsString(bean)
        def decoded = tomlMapper.readValue(toml, Argument.of(ExcludedBean))

        then:
        // no ; micronaut.serde.serialization.inclusion
        toml == ""
        decoded.text == null
    }

    void "non-empty byte arrays round trip through base64"() {
        given:
        def bean = new ByteBean(data: [1, 2, 3, 4] as byte[])

        when:
        def toml = tomlMapper.writeValueAsString(bean)
        def decoded = tomlMapper.readValue(toml, Argument.of(ByteBean))

        then:
        toml == "data = 'AQIDBA=='\n"
        decoded.data == [1, 2, 3, 4] as byte[]
    }

    void "empty byte arrays follow serde non-empty inclusion defaults"() {
        given:
        def bean = new ByteBean(data: new byte[0])

        when:
        def toml = tomlMapper.writeValueAsString(bean)
        def decoded = tomlMapper.readValue(toml, Argument.of(ByteBean))

        then:
        toml == ""
        decoded.data == null
    }

    @Serdeable
    static class ExcludedBean {
        String text
    }

    @Serdeable
    static class ByteBean {
        byte[] data
    }

    void "raw map empty string values stay empty strings rather than null"() {
        expect:
        tomlMapper.readValue("foo = ''\n", Argument.mapOf(String, Object)).foo == ""
    }

    void "writeValueToTree returns null nodes for null inputs"() {
        expect:
        tomlMapper.writeValueToTree(null).isNull()
        tomlMapper.writeValueToTree(Argument.of(Book), null).isNull()
    }

    void "readValueFromTree returns null for null node input"() {
        expect:
        tomlMapper.readValueFromTree(JsonNode.nullNode(), Argument.of(Book)) == null
    }

    void "broken input streams fail cleanly through the public toml mapper"() {
        given:
        def input = new InputStream() {
            @Override
            int read() throws IOException {
                throw new IOException("Test stream failure")
            }
        }

        when:
        tomlMapper.readValue(input, Argument.of(Map))

        then:
        Exception e = thrown()
        e.message.contains("Test stream failure") || e.message.contains("I/O error") || e.cause?.message?.contains("Test stream failure")
    }

    void "cyclic self references fail quickly and safely during string writes"() {
        given:
        List<Object> list = new ArrayList<>()
        list.add(list)

        when:
        tomlMapper.writeValueAsString(list)

        then:
        Exception e = thrown()
        e.message.contains("nesting depth") || e.message.contains("Maximum depth exceeded")
    }

    void "cyclic self references fail quickly and safely during byte writes"() {
        given:
        List<Object> list = new ArrayList<>()
        list.add(list)

        when:
        tomlMapper.writeValueAsBytes(list)

        then:
        Exception e = thrown()
        e.message.contains("nesting depth") || e.message.contains("Maximum depth exceeded")
    }

    void "unpaired surrogates are rejected when writing #description"() {
        when:
        tomlMapper.writeValueAsString(value)

        then:
        def e = thrown(io.micronaut.serde.exceptions.SerdeException)
        e.message.contains("TOML string contains unsupported characters")

        where:
        description    | value
        "string value" | [abc: "a\uD800b"]
        "key"          | ["a\uDC00b": 1]
        "nested key"   | ["a\uD800": [b: 1]]
    }

    void "valid surrogate pairs are written as-is"() {
        expect:
        tomlMapper.writeValueAsString([abc: "a\uD83D\uDE00b"]) == "abc = 'a\uD83D\uDE00b'\n"
    }

    void "cloneWithConfiguration applies the deserialization configuration"() {
        given:
        def ctx = ApplicationContext.run(['micronaut.serde.deserialization.ignore-unknown': false])
        def strict = tomlMapper.cloneWithConfiguration(null, null, ctx.getBean(DeserializationConfiguration))
        def toml = "title = 'Micronaut in Action'\nisbn = '123'\n"

        when:
        strict.readValue(toml, Argument.of(Book))

        then:
        def e = thrown(SerdeException)
        e.message.contains("Unknown property [isbn]")
        tomlMapper.readValue(toml, Argument.of(Book)).title == "Micronaut in Action"

        cleanup:
        ctx.close()
    }

    void "cloneWithConfiguration applies the serde configuration to toml parsing"() {
        given:
        def ctx = ApplicationContext.run(['micronaut.serde.maximum-nesting-depth': 2])
        def shallow = tomlMapper.cloneWithConfiguration(ctx.getBean(SerdeConfiguration), null, null)
        def toml = "foo = { bar = { baz = { qux = 'value' } } }\n"

        when:
        shallow.readValue(toml, Argument.of(Map))

        then:
        def e = thrown(SerdeException)
        e.message.contains("Maximum depth exceeded")
        tomlMapper.readValue(toml, Argument.of(Map)).foo.bar.baz.qux == "value"

        cleanup:
        ctx.close()
    }

    void "cloneWithConfiguration keeps the toml and serde configuration it is not given"() {
        given:
        def ctx = ApplicationContext.run([
                'micronaut.serde.maximum-nesting-depth'           : 2,
                'micronaut.serde.toml.write-features.write-layout': 'inline'
        ])
        def strictCtx = ApplicationContext.run(['micronaut.serde.deserialization.ignore-unknown': false])
        def strict = ctx.getBean(TomlObjectMapper).cloneWithConfiguration(null, null, strictCtx.getBean(DeserializationConfiguration))

        when:
        strict.readValue("title = 'Micronaut in Action'\nisbn = '123'\n", Argument.of(Book))

        then:
        def unknown = thrown(SerdeException)
        unknown.message.contains("Unknown property [isbn]")

        when:
        strict.readValue("foo = { bar = { baz = { qux = 'value' } } }\n", Argument.of(Map))

        then:
        def depth = thrown(SerdeException)
        depth.message.contains("Maximum depth exceeded")
        strict.writeValueAsString(new Book("Micronaut in Action", 320, new Book.Author("Ada"))) ==
                "title = 'Micronaut in Action'\npages = 320\nauthor = {name = 'Ada'}\n"

        cleanup:
        ctx.close()
        strictCtx.close()
    }

    void "cloneWithConfiguration applies the coercion configuration"() {
        given:
        def ctx = ApplicationContext.run(['micronaut.serde.deserialization.accept-float-as-int': false])
        def strict = tomlMapper.cloneWithConfiguration(null, null, ctx.getBean(DeserializationConfiguration))
        def toml = "pages = 3.5\n"
        def tree = JsonNode.createObjectNode([pages: JsonNode.createNumberNode(3.5d)])

        when:
        strict.readValue(toml, Argument.of(Book))

        then:
        def fromToml = thrown(SerdeException)
        fromToml.message.contains("Cannot coerce a floating point value to an integer")
        tomlMapper.readValue(toml, Argument.of(Book)).pages == 3

        when:
        strict.readValueFromTree(tree, Argument.of(Book))

        then:
        def fromTree = thrown(SerdeException)
        fromTree.message.contains("Cannot coerce a floating point value to an integer")
        tomlMapper.readValueFromTree(tree, Argument.of(Book)).pages == 3

        cleanup:
        ctx.close()
    }

    void "cloneWithConfiguration uses the given introspections"() {
        given:
        List<Class<?>> lookups = []
        def introspections = new SerdeIntrospections() {
            @Override
            <T> BeanIntrospection<T> getSerializableIntrospection(Argument<T> type) {
                serdeIntrospections.getSerializableIntrospection(type)
            }

            @Override
            <T> BeanIntrospection<T> getDeserializableIntrospection(Argument<T> type) {
                lookups << type.type
                serdeIntrospections.getDeserializableIntrospection(type)
            }
        }
        def mapper = tomlMapper.cloneWithConfiguration(null, null, null, introspections)

        when:
        ExcludedBean bean = mapper.readValue("text = 'value'\n", Argument.of(ExcludedBean))

        then:
        bean.text == "value"
        lookups.contains(ExcludedBean)
    }
}
