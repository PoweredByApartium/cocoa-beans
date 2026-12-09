/*
 * Copyright 2024 Apartium
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy of this software and associated documentation files (the "Software"), to deal in the Software without restriction, including without limitation the rights to use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of the Software, and to permit persons to whom the Software is furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */

package net.apartium.cocoabeans.commands;

import net.apartium.cocoabeans.commands.exception.InvalidUsageResponse;
import net.apartium.cocoabeans.commands.parsers.ArgumentParser;
import net.apartium.cocoabeans.commands.parsers.EmptyInputCapableParser;
import net.apartium.cocoabeans.commands.requirements.Requirement;
import net.apartium.cocoabeans.commands.requirements.RequirementEvaluationContext;
import net.apartium.cocoabeans.structs.Entry;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/* package-private */ class CommandOption {

    private final CommandManager commandManager;

    private final List<RegisteredVariant> registeredVariants = new ArrayList<>();
    private CommandInfo commandInfo = new CommandInfo(List.of(), List.of(), List.of());

    private final Map<String, CommandBranchProcessor> keywordIgnoreCaseMap = new HashMap<>();
    private final Map<String, CommandBranchProcessor> keywordMap = new HashMap<>();
    private final List<Entry<RegisterArgumentParser<?>, CommandBranchProcessor>> argumentTypeHandlerMap = new ArrayList<>();
    private final List<Entry<RegisterArgumentParser<?>, CommandBranchProcessor>> argumentTypeOptionalHandlerMap = new ArrayList<>();

    CommandOption(CommandManager commandManager) {
        this.commandManager = commandManager;
    }

    CommandContextImpl handle(RegisteredCommand registeredCommand, String commandName, String[] args, Sender sender, int index) {
        if (args.length == 0 && index == 0) {
            if (!registeredVariants.isEmpty() && argumentTypeOptionalHandlerMap.isEmpty())
                return new CommandContextImpl(
                    sender,
                    commandInfo,
                    this,
                    null,
                    args,
                    commandName,
                    new HashMap<>()
                );

            return handleOptional(registeredCommand, commandName, args, sender, index);
        }


        if (args.length <= index)
            return handleOptional(registeredCommand, commandName, args, sender, index);


        CommandContextImpl commandError = null;
        CommandBranchProcessor commandBranchProcessor = keywordMap.get(args[index]);
        if (commandBranchProcessor == null)
            commandBranchProcessor = keywordIgnoreCaseMap.get(args[index].toLowerCase());

        if (commandBranchProcessor != null) {
            CommandContextImpl result = commandBranchProcessor.handle(
                    registeredCommand,
                    commandName,
                    args,
                    sender,
                    index + 1
            );

            if (result != null && !result.hasError())
                return result;

            commandError = result;
        }

        SimpleCommandProcessingContext context = new SimpleCommandProcessingContext(sender, commandName, args, index);

        for (Entry<RegisterArgumentParser<?>, CommandBranchProcessor> entry : argumentTypeHandlerMap) {
            ArgumentParser<?> typeParser = entry.key().parser();
            context.clearReports();

            Optional<? extends ArgumentParser.ParseResult<?>> parse = typeParser.parse(context);

            if (parse.isEmpty()) {
                if (!entry.key().optionalNotMatch()) {
                    if (context.getReport() == null)
                        continue;

                    if (commandError == null || commandError.error().get().getDepth() < context.getReport().getDepth())
                        commandError = new CommandContextImpl(sender, null, null, context.getReport(), args, commandName, new HashMap<>());

                    continue;
                }

                CommandContextImpl result;

                result = entry.value().handle(
                        registeredCommand,
                        commandName,
                        args,
                        sender,
                        index + 1
                );

                if (result == null)
                    continue;

                if (result.hasError()) {
                    if (commandError == null || commandError.error().get().getDepth() < result.error().get().getDepth())
                        commandError = result;
                    continue;
                }

                result.parsedArgs()
                        .computeIfAbsent(typeParser.getArgumentType(), clazz -> new ArrayList<>())
                        .add(0, Optional.empty());

                return result;
            }

            int newIndex = parse.get().newIndex();

            if (newIndex <= index) {
                if (newIndex != index || !(typeParser instanceof EmptyInputCapableParser))
                    throw new RuntimeException("There is an exception with " + typeParser.getClass().getName() + " return new index that is smaller than current index");
            }

            CommandContextImpl result = entry.value().handle(
                    registeredCommand,
                    commandName,
                    args,
                    sender,
                    newIndex
            );

            if (result == null)
                continue;

            if (result.hasError()) {
                if (commandError == null || commandError.error().get().getDepth() < result.error().get().getDepth())
                    commandError = result;

                continue;
            }

            result.parsedArgs()
                    .computeIfAbsent(typeParser.getArgumentType(), clazz -> new ArrayList<>())
                    .add(0, parse.get().result());

            return result;
        }

        if (commandError != null)
            return commandError;

        // return invalid usage
        return new CommandContextImpl(
                sender,
                null,
                null,
                new InvalidUsageResponse(commandName, args, index),
                args,
                commandName,
                Map.of()
        );
    }

    @Nullable
    /* package-private */ CommandContextImpl handleOptional(RegisteredCommand registeredCommand, String commandName, String[] args, Sender sender, int index) {
        CommandContextImpl error = null;

        for (var entry : argumentTypeOptionalHandlerMap) {
            CommandContextImpl result = entry.value().handle(
                    registeredCommand,
                    commandName,
                    args,
                    sender,
                    index + 1
            );


            if (result == null) {
                if (!registeredVariants.isEmpty())
                    return new CommandContextImpl(
                            sender,
                            commandInfo,
                            this,
                            null,
                            args,
                            commandName,
                            new HashMap<>()
                    );

                continue;
            }

            if (result.hasError()) {
                if (error == null || error.error().get().getDepth() < result.error().get().getDepth())
                    error = result;

                continue;
            }


            result.parsedArgs()
                    .computeIfAbsent(entry.key().parser().getArgumentType(), clazz -> new ArrayList<>())
                    .add(0, Optional.empty());

            return result;
        }

        return null;
    }

    public Set<TabCompletionEvaluationResult> handleTabCompletion(RegisteredCommand registeredCommand, String commandName, String[] args, Sender sender, int index) {
        if (args.length <= index)
            return Set.of();

        if (args.length - 1 == index) {
            Set<TabCompletionEvaluationResult> result = new HashSet<>();

            for (var entry : keywordMap.entrySet()) {
                if (!entry.getKey().startsWith(args[index]))
                    continue;

                if (!entry.getValue().haveAnyRequirementsMeet(sender, commandName, args, index))
                    continue;

                result.add(new TabCompletionEvaluationResult(
                        Set.of(entry.getKey()),
                        commandManager.getKeywordPriority()
                ));
            }

            for (var entry : keywordIgnoreCaseMap.entrySet()) {
                if (!entry.getKey().startsWith(args[index].toLowerCase()))
                    continue;

                if (!entry.getValue().haveAnyRequirementsMeet(sender, commandName, args, index))
                    continue;

                result.add(new TabCompletionEvaluationResult(
                        Set.of(entry.getKey()),
                        commandManager.getKeywordPriority()
                ));
            }

            for (Entry<RegisterArgumentParser<?>, CommandBranchProcessor> entry : argumentTypeHandlerMap) {
                if (entry.key().parser() instanceof EmptyInputCapableParser) {
                    handleEmptyInputCapableTabCompletion(entry, registeredCommand, commandName, args, sender, index, result);
                    continue;
                }

                if (!entry.value().haveAnyRequirementsMeet(sender, commandName, args, index))
                    continue;

                Optional<ArgumentParser.TabCompletionResult> tabCompletionResult = entry.key().tabCompletion(new SimpleCommandProcessingContext(sender, commandName, args, index));
                if (tabCompletionResult.isEmpty()) {
                    if (entry.key().isOptional()) {
                        if (!entry.key().optionalNotMatch())
                            continue;

                        result.addAll(entry.value().handleTabCompletion(registeredCommand, commandName, args, sender, index + 1));
                    }

                    continue;
                }

                ArgumentParser.TabCompletionResult completionResult = tabCompletionResult.get();
                result.add(new TabCompletionEvaluationResult(
                        completionResult.result(),
                        completionResult.priority()
                ));
            }

            return result;
        }

        Set<TabCompletionEvaluationResult> result = new HashSet<>();
        CommandBranchProcessor commandBranchProcessor = keywordMap.get(args[index]);
        if (commandBranchProcessor != null) {
            Set<TabCompletionEvaluationResult> completions = commandBranchProcessor.handleTabCompletion(
                    registeredCommand,
                    commandName,
                    args,
                    sender,
                    index + 1
            );
            if (!completions.isEmpty())
                result.addAll(completions);
        }

        commandBranchProcessor = keywordIgnoreCaseMap.get(args[index].toLowerCase());
        if (commandBranchProcessor != null) {
            Set<TabCompletionEvaluationResult> completions = commandBranchProcessor.handleTabCompletion(
                    registeredCommand,
                    commandName,
                    args,
                    sender,
                    index + 1
            );

            if (!completions.isEmpty())
                result.addAll(completions);
        }

        for (Entry<RegisterArgumentParser<?>, CommandBranchProcessor> entry : argumentTypeHandlerMap) {
            ArgumentParser<?> typeParser = entry.key();

            if (entry.key().parser() instanceof EmptyInputCapableParser) {
                handleEmptyInputCapableTabCompletion(entry, registeredCommand, commandName, args, sender, index, result);
                continue;
            }

            if (typeParser.isSupportMultipleArguments()) {
                Optional<ArgumentParser.TabCompletionResult> tabCompletionResult = typeParser.tabCompletion(new SimpleCommandProcessingContext(
                        sender,
                        commandName,
                        args,
                        index
                ));

                if (tabCompletionResult.isPresent()) {
                    if (tabCompletionResult.get().newIndex() < args.length)
                        continue;

                    ArgumentParser.TabCompletionResult completionResult = tabCompletionResult.get();
                    result.add(new TabCompletionEvaluationResult(
                            completionResult.result(),
                            completionResult.priority()
                    ));
                    continue;
                }
            }

            OptionalInt parse = typeParser.tryParse(new SimpleCommandProcessingContext(sender, commandName, args, index));
            if (parse.isEmpty()) {
                if (!entry.value().haveAnyRequirementsMeet(sender, commandName, args, index))
                    continue;

                Optional<ArgumentParser.TabCompletionResult> tabCompletionResult = entry.key().tabCompletion(new SimpleCommandProcessingContext(sender, commandName, args, index));
                if (tabCompletionResult.isEmpty()) {
                    if (entry.key().isOptional()) {
                        if (!entry.key().optionalNotMatch())
                            continue;

                        result.addAll(entry.value().handleTabCompletion(registeredCommand, commandName, args, sender, index + 1));
                    }

                    continue;
                }

                if (tabCompletionResult.get().newIndex() < args.length)
                    continue;

                ArgumentParser.TabCompletionResult completionResult = tabCompletionResult.get();
                result.add(new TabCompletionEvaluationResult(
                        completionResult.result(),
                        completionResult.priority()
                ));
                continue;
            }

            if (parse.getAsInt() <= args.length) {
                if (entry.value().haveAnyRequirementsMeet(sender, commandName, args, index)) {
                    Optional<ArgumentParser.TabCompletionResult> tabCompletionResult = entry.key().tabCompletion(new SimpleCommandProcessingContext(sender, commandName, args, index));
                    if (tabCompletionResult.isPresent()) {
                        ArgumentParser.TabCompletionResult completionResult = tabCompletionResult.get();
                        if (completionResult.newIndex() >= args.length) {
                            result.add(new TabCompletionEvaluationResult(
                                    completionResult.result(),
                                    completionResult.priority()
                            ));
                            continue;
                        }
                    }
                }
            }

            int newIndex = parse.getAsInt();

            if (newIndex <= index)
                throw new RuntimeException("There is an exception with " + typeParser.getClass().getName() + " return new index that isn't bigger then current index");

            Set<TabCompletionEvaluationResult> completionResults = entry.value().handleTabCompletion(registeredCommand, commandName, args, sender, newIndex);
            if (completionResults.isEmpty())
                continue;

            result.addAll(completionResults);
        }

        return result;
    }

    /**
     * A parser that may consume nothing offers its own completions,
     * and lets the branch after it complete from wherever the parser stopped
     */
    private void handleEmptyInputCapableTabCompletion(Entry<RegisterArgumentParser<?>, CommandBranchProcessor> entry, RegisteredCommand registeredCommand, String commandName, String[] args, Sender sender, int index, Set<TabCompletionEvaluationResult> result) {
        if (!entry.value().haveAnyRequirementsMeet(sender, commandName, args, index))
            return;

        entry.key().tabCompletion(new SimpleCommandProcessingContext(sender, commandName, args, index))
                .filter(completionResult -> completionResult.newIndex() >= args.length)
                .ifPresent(completionResult -> result.add(new TabCompletionEvaluationResult(
                        completionResult.result(),
                        completionResult.priority()
                )));

        OptionalInt parse = entry.key().tryParse(new SimpleCommandProcessingContext(sender, commandName, args, index));
        if (parse.isEmpty())
            return;

        int newIndex = parse.getAsInt();
        if (newIndex < index)
            throw new RuntimeException("There is an exception with " + entry.key().parser().getClass().getName() + " return new index that is smaller than current index");

        if (newIndex >= args.length)
            return;

        result.addAll(entry.value().handleTabCompletion(registeredCommand, commandName, args, sender, newIndex));
    }

    private static String combineLabel(String currentLabel, String additionLabel) {
        boolean needSpace = !currentLabel.isEmpty();
        return currentLabel + (needSpace ? " " : "") + additionLabel;
    }

    public List<HelpMenuEntry> generateHelpMenuEntries(Set<Requirement> currentRequirement, String currentLabel, RequirementEvaluationContext requirementContext) {
        List<HelpMenuEntry> result = new ArrayList<>();

        if (!registeredVariants.isEmpty() && registeredVariants.stream().noneMatch(RegisteredVariant::hidden)) {
            RegisteredVariant variant = registeredVariants.get(0);
            result.add(new HelpMenuEntry(currentLabel, commandInfo, currentRequirement, variant.section(), variant.since(), variant.id()));
        }

        keywordMap.forEach((keyword, commandBranchProcessor) ->
                result.addAll(commandBranchProcessor.generateHelpMenuEntries(combineLabel(currentLabel, keyword), requirementContext))
        );

        keywordIgnoreCaseMap.forEach((keyword, commandBranchProcessor) ->
                result.addAll(commandBranchProcessor.generateHelpMenuEntries(combineLabel(currentLabel, keyword), requirementContext))
        );


        for (Entry<RegisterArgumentParser<?>, CommandBranchProcessor> entry : argumentTypeHandlerMap) {
            RegisterArgumentParser<?> typeParser = entry.key();
            CommandBranchProcessor commandBranchProcessor = entry.value();

            result.addAll(commandBranchProcessor.generateHelpMenuEntries(combineLabel(currentLabel, String.format("<%s>", typeParser.getKeyword())), requirementContext));
        }

        for (Entry<RegisterArgumentParser<?>, CommandBranchProcessor> entry : argumentTypeOptionalHandlerMap) {
            RegisterArgumentParser<?> typeParser = entry.key();
            CommandBranchProcessor commandBranchProcessor = entry.value();

            result.addAll(commandBranchProcessor.generateHelpMenuEntries(combineLabel(currentLabel, String.format("<?%s>", typeParser.getKeyword())), requirementContext));
        }

        return result;
    }


    public List<RegisteredVariant> getRegisteredCommandVariants() {
        return registeredVariants;
    }

    public CommandInfo getCommandInfo() {
        return commandInfo;
    }

    public void setCommandInfo(CommandInfo commandInfo) {
        this.commandInfo = commandInfo;
    }

    public List<Entry<RegisterArgumentParser<?>, CommandBranchProcessor>> getArgumentTypeHandlerMap() {
        return argumentTypeHandlerMap;
    }

    public List<Entry<RegisterArgumentParser<?>, CommandBranchProcessor>> getOptionalArgumentTypeHandlerMap() {
        return argumentTypeOptionalHandlerMap;
    }

    public Map<String, CommandBranchProcessor> getKeywordIgnoreCaseMap() {
        return keywordIgnoreCaseMap;
    }

    public Map<String, CommandBranchProcessor> getKeywordMap() {
        return keywordMap;
    }

}
