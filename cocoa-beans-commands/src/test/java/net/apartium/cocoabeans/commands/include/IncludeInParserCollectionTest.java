package net.apartium.cocoabeans.commands.include;

import net.apartium.cocoabeans.commands.CommandTestBase;
import net.apartium.cocoabeans.commands.option.NamedArgument;
import net.apartium.cocoabeans.commands.parsers.ArgumentParser;
import net.apartium.cocoabeans.commands.parsers.option.NamedArgumentParser;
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

    @Test
    void subClassAddsCollectionsAndMethodsToSuperClassGroup() {
        testCommandManager.addCommand(new IncludeInParserCollectionCommandTest.Child());

        testCommandManager.handle(sender, "collchild", "run -a -b -g".split(" "));

        assertEquals(List.of("true true true"), sender.getMessages());
    }

    @Test
    void superClassGroupIsNotAffectedBySubClass() {
        testCommandManager.addCommand(new IncludeInParserCollectionCommandTest.Child());
        testCommandManager.addCommand(new IncludeInParserCollectionCommandTest.Base());

        testCommandManager.handle(sender, "collbase", "run -a".split(" "));

        assertEquals(List.of("true false false"), sender.getMessages());
    }

    @Test
    void duplicateFormsInsideCollectionAreRejected() {
        Exception e = assertThrows(Exception.class, () -> testCommandManager.addCommand(new IncludeInParserCollectionCommandTest.DuplicateForms()));
        assertTrue(messages(e).contains("already registered"), messages(e));
    }

    @Test
    void collectionExtendsParserFromTheManager() {
        testCommandManager.registerArgumentTypeHandler(new NamedArgumentParser(
                "manager-coll-args",
                List.of(IncludeInParserCollectionCommandTest.InheritCollection.BASE)
        ));
        testCommandManager.addCommand(new IncludeInParserCollectionCommandTest.InheritCollection());

        testCommandManager.handle(sender, "collinherit", "run -b -e -f".split(" "));

        assertEquals(List.of("true true true"), sender.getMessages());
    }

    @Test
    void groupWithOnlyAnEmptyCollectionIsValid() {
        testCommandManager.addCommand(new IncludeInParserCollectionCommandTest.OnlyEmpty());

        testCommandManager.handle(sender, "collonlyempty", "run".split(" "));

        assertEquals(List.of("ran"), sender.getMessages());
    }

    @Test
    void defaultSingleIncludeBehavesLikeCollectionInclude() {
        NamedArgumentParser empty = new NamedArgumentParser("k", 0);
        NamedArgument a = NamedArgument.flag("a", "alpha");
        NamedArgument b = NamedArgument.flag("b", "beta");

        ArgumentParser<?> single = empty.include(a);
        ArgumentParser<?> collection = empty.include(List.of(a));

        assertInstanceOf(NamedArgumentParser.class, single);
        assertEquals(collection.getKeyword(), single.getKeyword());
        assertEquals(collection.getPriority(), single.getPriority());

        // both keep working as base for further includes
        assertInstanceOf(NamedArgumentParser.class, ((NamedArgumentParser) single).include(b));
        assertInstanceOf(NamedArgumentParser.class, ((NamedArgumentParser) collection).include(List.of(b)));
    }

    @Test
    void includeDoesNotMutateTheOriginalParser() {
        NamedArgumentParser empty = new NamedArgumentParser("k", 0);
        NamedArgument a = NamedArgument.flag("a", "alpha");

        // would throw "already registered" on the second call if the first one changed `empty`
        assertDoesNotThrow(() -> {
            empty.include(a);
            empty.include(List.of(a));
        });
    }

    @Test
    void includeRejectsConflictingForms() {
        NamedArgumentParser base = new NamedArgumentParser("k", List.of(NamedArgument.flag("a", "alpha")));

        assertThrows(IllegalArgumentException.class, () -> base.include(NamedArgument.flag("a", "other")));
        assertThrows(IllegalArgumentException.class, () -> base.include(List.of(NamedArgument.flag("b", "alpha"))));
    }

    private static String messages(Throwable t) {
        StringBuilder sb = new StringBuilder();
        for (; t != null; t = t.getCause())
            sb.append(t).append('\n');
        return sb.toString();
    }

}
