package net.apartium.cocoabeans.commands.include;

import net.apartium.cocoabeans.commands.CommandTestBase;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class IncludeInParserCollectionTest extends CommandTestBase {

    @Test
    void listFieldIncludesEveryElement() {
        testCommandManager.addCommand(new IncludeInParserCollectionCommandTest.ListField());

        testCommandManager.handle(sender, "coll", "run -a -b".split(" "));

        assertEquals(List.of("a: true", "b: true"), sender.getMessages());
    }

    @Test
    void elementsOfCollectionAreOptional() {
        testCommandManager.addCommand(new IncludeInParserCollectionCommandTest.ListField());

        testCommandManager.handle(sender, "coll", "run --beta".split(" "));

        assertEquals(List.of("a: false", "b: true"), sender.getMessages());
    }

    @Test
    void setFieldOfSubtypeIncludesEveryElement() {
        testCommandManager.addCommand(new IncludeInParserCollectionCommandTest.SetField());

        testCommandManager.handle(sender, "collset", "run -a --beta".split(" "));

        assertEquals(List.of("a: true", "b: true"), sender.getMessages());
    }

    @Test
    void methodsAreIncluded() {
        testCommandManager.addCommand(new IncludeInParserCollectionCommandTest.MethodSource());

        testCommandManager.handle(sender, "collmethod", "run -s -x -y".split(" "));

        assertEquals(List.of("s: true", "x: true", "y: true"), sender.getMessages());
    }

    @Test
    void singleAndCollectionShareAGroup() {
        testCommandManager.addCommand(new IncludeInParserCollectionCommandTest.Mixed());

        testCommandManager.handle(sender, "collmixed", "run -a -c".split(" "));

        assertEquals(List.of("true false true"), sender.getMessages());
    }

    @Test
    void emptyCollectionAddsNothing() {
        testCommandManager.addCommand(new IncludeInParserCollectionCommandTest.EmptyCollection());

        testCommandManager.handle(sender, "collempty", "run -a".split(" "));

        assertEquals(List.of("a: true"), sender.getMessages());
    }

    @Test
    void nullCollectionFieldIsRejected() {
        Exception e = assertThrows(Exception.class, () -> testCommandManager.addCommand(new IncludeInParserCollectionCommandTest.NullCollection()));
        assertTrue(messages(e).contains("null"), messages(e));
    }

    @Test
    void methodReturningNullIsRejected() {
        Exception e = assertThrows(Exception.class, () -> testCommandManager.addCommand(new IncludeInParserCollectionCommandTest.NullMethod()));
        assertTrue(messages(e).contains("returns null"), messages(e));
    }

    @Test
    void collectionOfWrongElementTypeIsRejected() {
        Exception e = assertThrows(Exception.class, () -> testCommandManager.addCommand(new IncludeInParserCollectionCommandTest.WrongElementType()));
        assertTrue(messages(e).contains("is not an instance of"), messages(e));
    }

    @Test
    void methodOfWrongReturnTypeIsRejected() {
        Exception e = assertThrows(Exception.class, () -> testCommandManager.addCommand(new IncludeInParserCollectionCommandTest.WrongMethodType()));
        assertTrue(messages(e).contains("is not an instance of"), messages(e));
    }

    @Test
    void methodWithParametersIsRejected() {
        Exception e = assertThrows(Exception.class, () -> testCommandManager.addCommand(new IncludeInParserCollectionCommandTest.MethodWithParameters()));
        assertTrue(messages(e).contains("no parameters"), messages(e));
    }

    @Test
    void wildcardCollectionIsSupported() {
        testCommandManager.addCommand(new IncludeInParserCollectionCommandTest.WildcardCollection());

        testCommandManager.handle(sender, "collwildcard", "run -w".split(" "));

        assertEquals(List.of("w: true"), sender.getMessages());
    }

    @Test
    void declaredTypeIsNotUsedForValidation() {
        testCommandManager.addCommand(new IncludeInParserCollectionCommandTest.ObjectTyped());

        testCommandManager.handle(sender, "collobject", "run -a -b".split(" "));

        assertEquals(List.of("true true"), sender.getMessages());
    }

    @Test
    void nullElementIsRejected() {
        Exception e = assertThrows(Exception.class, () -> testCommandManager.addCommand(new IncludeInParserCollectionCommandTest.NullElement()));
        assertTrue(messages(e).contains("null element"), messages(e));
    }

    @Test
    void elementOfWrongTypeInsideWiderCollectionIsRejected() {
        Exception e = assertThrows(Exception.class, () -> testCommandManager.addCommand(new IncludeInParserCollectionCommandTest.MixedElementTypes()));
        assertTrue(messages(e).contains("is not an instance of"), messages(e));
    }

    private static String messages(Throwable t) {
        StringBuilder sb = new StringBuilder();
        for (; t != null; t = t.getCause())
            sb.append(t).append('\n');
        return sb.toString();
    }

}
