package net.apartium.cocoabeans.commands.option;

import net.apartium.cocoabeans.commands.CommandManager;
import net.apartium.cocoabeans.commands.CommandTestBase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NamedArgumentTabCompletionTest extends CommandTestBase {

    @Override
    @BeforeEach
    public void before() {
        super.before();
        testCommandManager.registerArgumentTypeHandler(CommandManager.COMMON_PARSERS);
        testCommandManager.registerArgumentTypeHandler(new Priority.Parser());
        testCommandManager.addCommand(new NamedArgumentCommandTest());
    }

    @Test
    void emptyInputSuggestsFormsAndWhatComesAfter() {
        assertEquals(
                Set.of("sound", "testb", "test", "-v", "--volume", "--pitch", "-p", "--priority", "-l", "--loud", "-f", "--fast"),
                complete("")
        );
    }

    @Test
    void dashSuggestsForms() {
        assertEquals(
                Set.of("-v", "--volume", "--pitch", "-p", "--priority", "-l", "--loud", "-f", "--fast"),
                complete("-")
        );

        assertEquals(
                Set.of("--volume", "--pitch", "--priority", "--loud", "--fast"),
                complete("--")
        );

        assertEquals(Set.of("--pitch", "--priority"), complete("--p"));
        assertEquals(Set.of("--priority"), complete("--pr"));
        assertEquals(Set.of(), complete("--nope"));
    }

    @Test
    void afterKeyword() {
        assertEquals(
                Set.of("-v", "--volume", "--pitch", "-p", "--priority", "-l", "--loud", "-f", "--fast"),
                complete("testB", "")
        );

        assertEquals(Set.of("--loud"), complete("testB", "--l"));
    }

    @Test
    void usedArgumentsAreNotSuggestedAgain() {
        assertEquals(
                Set.of("test", "-v", "--volume", "--pitch", "-p", "--priority", "-f", "--fast"),
                complete("-l", "")
        );

        assertEquals(
                Set.of("test", "-v", "--volume", "--pitch", "-p", "--priority"),
                complete("--loud", "-f", "")
        );

        assertEquals(
                Set.of("-p", "--pitch", "--priority", "-l", "--loud", "-f", "--fast"),
                complete("-v", "10", "-")
        );

        assertEquals(Set.of(), complete("-l", "--lo"));
    }

    @Test
    void flagCluster() {
        assertEquals(Set.of("-l", "-lf"), complete("-l"));
        assertEquals(Set.of("-lf"), complete("-lf"));
        assertEquals(Set.of("-f", "-fl"), complete("-f"));
        assertEquals(Set.of(), complete("-ll"));
        assertEquals(Set.of("-f"), complete("-l", "-f"));

        assertEquals(Set.of("-v"), complete("-v"));
    }

    @Test
    void optionValue() {
        assertEquals(Set.of("lowest", "low", "medium", "high", "highest"), complete("-p", ""));
        assertEquals(Set.of("lowest", "low"), complete("--priority", "lo"));
        assertEquals(Set.of("high", "highest"), complete("-l", "-p", "hi"));
        assertEquals(Set.of(), complete("-p", "nope"));
    }

    @Test
    void afterNamedArguments() {
        assertEquals(Set.of("test"), complete("-l", "t"));
        assertEquals(Set.of("test"), complete("-p", "high", "te"));
        assertEquals(Set.of("test", "testb"), complete("te"));
    }

    @Test
    void invalidNamedArguments() {
        assertEquals(Set.of(), complete("-x", ""));
        assertEquals(Set.of(), complete("-l", "-l", ""));
        assertEquals(Set.of(), complete("-p", "nope", ""));
    }

    @Test
    void requirement() {
        assertEquals(Set.of("-p", "--pitch", "-l", "--loud"), complete("sound", ""));
        assertEquals(Set.of(), complete("sound", "--v"));

        sender.addPermission("sound.volume");

        assertEquals(Set.of("-v", "--volume", "-p", "--pitch", "-l", "--loud"), complete("sound", ""));
        assertEquals(Set.of("--volume"), complete("sound", "--v"));
    }

    private Set<String> complete(String... args) {
        return Set.copyOf(testCommandManager.handleTabComplete(sender, "named", args));
    }

}
