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

import net.apartium.cocoabeans.Dispensers;
import net.apartium.cocoabeans.commands.exception.BadCommandResponse;
import net.apartium.cocoabeans.commands.exception.CommandException;
import net.apartium.cocoabeans.commands.exception.HandleExceptionVariant;
import net.apartium.cocoabeans.commands.exception.UnknownCommandResponse;
import net.apartium.cocoabeans.commands.lexer.CommandLexer;
import net.apartium.cocoabeans.commands.parsers.*;
import net.apartium.cocoabeans.commands.requirements.*;
import net.apartium.cocoabeans.commands.virtual.VirtualCommandDefinition;
import org.jetbrains.annotations.ApiStatus;

import java.lang.annotation.Annotation;
import java.lang.reflect.AnnotatedElement;
import java.util.*;
import java.util.function.Function;
import java.util.logging.Logger;
import java.util.stream.Collectors;

@ApiStatus.NonExtendable
public abstract class CommandManager {

    public static final Set<ArgumentParser<?>> COMMON_PARSERS = Set.of(
            new IntParser(0),
            new LongParser(0),
            new FloatParser(0),
            new DoubleParser(0),
            new BooleanParser(0),
            new StringParser(0),
            new StringsParser(0)
    );

    public static final int DEFAULT_KEYWORD_PRIORITY = 1000;

    protected final Map<String, RegisteredCommand> commandMap = new HashMap<>();
    private final ArgumentMapper argumentMapper;
    private final CommandLexer commandLexer;
    private final Logger logger;
    private int keywordPriority = DEFAULT_KEYWORD_PRIORITY;

    /* package-private */ final Map<Class<? extends ParserFactory>, ParserFactory> parserFactories = new HashMap<>();
    /* package-private */ final Map<Class<? extends ArgumentRequirementFactory>, ArgumentRequirementFactory> argumentRequirementFactories = new HashMap<>();
    /* package-private */ final Map<Class<? extends RequirementFactory>, RequirementFactory> requirementFactories = new HashMap<>();

    private final Map<Class<? extends Annotation>, RequirementFactory> externalRequirementFactories = new HashMap<>();
    private final List<Function<Map<String, Object>, Set<Requirement>>> metadataHandlers = new ArrayList<>();

    /* package-private */ final Map<String, ArgumentParser<?>> argumentTypeHandlerMap = new HashMap<>();

    protected CommandManager(Logger logger, ArgumentMapper argumentMapper, CommandLexer commandLexer) {
        this.logger = logger;
        this.argumentMapper = argumentMapper;
        this.commandLexer = commandLexer;
    }

    public void registerArgumentTypeHandler(ArgumentParser<?> argumentTypeHandler) {
        if (argumentTypeHandler instanceof ResolvableArgumentParser<?> resolvable && !resolvable.isResolved())
            argumentTypeHandler = resolvable.resolve(argumentTypeHandlerMap::get);

        argumentTypeHandlerMap.put(argumentTypeHandler.getKeyword(), argumentTypeHandler);
    }

    public void registerArgumentTypeHandler(Set<ArgumentParser<?>> argumentTypeHandlers) {
        // Parsers of the set may depend on each other, so all of them have to be known before any of them is resolved.
        // Resolved on the side, so a set that can't be resolved leaves nothing behind
        Map<String, ArgumentParser<?>> added = new HashMap<>();
        for (ArgumentParser<?> argumentTypeHandler : argumentTypeHandlers)
            added.put(argumentTypeHandler.getKeyword(), argumentTypeHandler);

        new ParserResolver(added, keyword -> {
            ArgumentParser<?> parser = added.get(keyword);
            return parser != null ? parser : argumentTypeHandlerMap.get(keyword);
        }).resolveAll();

        argumentTypeHandlerMap.putAll(added);
    }

    /**
     * Registers an external requirement factory for a specific annotation.
     * <p>
     * This allows overriding the default behavior of the annotation with a custom
     * factory implementation. Note that this registration only affects commands
     * registered after the factory is set. Commands registered prior to this
     * change will continue to use their previously assigned implementation.
     *
     * @param annotation the annotation class to override
     * @param factory    the custom factory implementation to be registered
     */
    @ApiStatus.AvailableSince("0.0.38")
    public void registerRequirementFactory(Class<? extends Annotation> annotation, RequirementFactory factory) {
        externalRequirementFactories.put(annotation, factory);
    }

    @ApiStatus.Internal
    private record SuggestionWithPriority(String suggestion, int priority) { }

    public List<String> handleTabComplete(Sender sender, String commandName, String[] args) {
        RegisteredCommand registeredCommand = commandMap.get(commandName.toLowerCase());
        if (registeredCommand == null) return List.of();
        if (args.length == 0) args = new String[0];
        return registeredCommand.getCommandBranchProcessor().handleTabCompletion(registeredCommand, commandName, args, sender, 0).stream()
                .flatMap(result -> result.suggestions().stream()
                        .map(suggestion -> new SuggestionWithPriority(suggestion, result.priority()))
                )
                .collect(Collectors.toMap(
                        SuggestionWithPriority::suggestion,
                        SuggestionWithPriority::priority,
                        Math::max
                ))
                .entrySet()
                .stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue()
                        .reversed()
                        .thenComparing(Map.Entry.comparingByKey())
                )
                .map(Map.Entry::getKey)
                .toList();
    }


    public boolean handle(Sender sender, String commandName, String[] args) throws Throwable {
        RegisteredCommand registeredCommand = commandMap.get(commandName.toLowerCase());
        if (registeredCommand == null)
            throw new UnknownCommandResponse(commandName).getError();

        CommandContextImpl context = registeredCommand.getCommandBranchProcessor().handle(
                registeredCommand,
                commandName,
                args,
                sender,
                0
        );

        if (context == null)
            return handleNullContext(sender, commandName, args, registeredCommand);


        if (context.hasError()) {
            BadCommandResponse err = context.error().get();
            if (handleError(context, sender, commandName, args, registeredCommand, err.getError()))
                return true;

            err.throwError();
            return false; // should never reach here
        }
        

        for (RegisteredVariant method : context.option().getRegisteredCommandVariants()) {
            try {
                if (invoke(context, sender, method))
                    return true;
            } catch (Exception e) {
                if (handleError(context, sender, commandName, args, registeredCommand, e))
                    return true;

                throw e;
            }
        }

        return handleFallback(sender, commandName, args, registeredCommand);
    }

    private boolean handleNullContext(Sender sender, String commandName, String[] args, RegisteredCommand registeredCommand) throws Exception {
        BadCommandResponse badCommandResponse = null;
        for (RegisteredCommand.RegisteredCommandNode listener : registeredCommand.getCommands()) {

            RequirementResult requirementResult = listener.requirements().meetsRequirements(new RequirementEvaluationContext(sender, commandName, args, 0));
            if (requirementResult.hasError()) {
                badCommandResponse = requirementResult.getError();
                break;
            }
        }

        // fall back will be called even if sender doesn't meet requirements
        if (handleFallback(sender, commandName, args, registeredCommand))
            return true;

        if (badCommandResponse != null) {
            if (handleError(null, sender, commandName, args, registeredCommand, badCommandResponse.getError()))
                return true;

            badCommandResponse.throwError();
            return false; // should never reach here
        }

        return false;
    }

    private boolean handleFallback(Sender sender, String commandName, String[] args, RegisteredCommand registeredCommand) {
        for (RegisteredCommand.RegisteredCommandNode listener : registeredCommand.getCommands()) {
            if (listener.listener().fallbackHandle(sender, commandName, args))
                return true;
        }

        CommandContext context = new CommandContextImpl(sender, registeredCommand.getCommandInfo(), null, null, args, commandName, Map.of());
        for (RegisteredCommand.VirtualCommandNode virtualNode : registeredCommand.getVirtualNodes()) {
            if (virtualNode.callback().apply(context))
                return true;
        }

        return false;
    }

    private boolean handleError(CommandContext context, Sender sender, String commandName, String[] args, RegisteredCommand registeredCommand, Throwable error) {
        for (HandleExceptionVariant handleExceptionVariant : registeredCommand.getHandleExceptionVariants()) {
            if (!handleExceptionVariant.exceptionType().isAssignableFrom(error.getClass()))
                continue;

            if (invokeException(handleExceptionVariant, context, sender, commandName, args, error))
                return true;
        }

        for (RegisteredCommand.RegisteredCommandNode listener : registeredCommand.getCommands()) {
            if (listener.listener().handleException(sender, commandName, args, error))
                return true;
        }

        if (handleFallback(sender, commandName, args, registeredCommand))
            return true;

        return false;
    }

    private boolean invokeException(HandleExceptionVariant handleExceptionVariant, CommandContext context, Sender sender, String commandName, String[] args, Throwable throwable) {
        Map<Class<?>, List<Object>> parsedArgs = new HashMap<>(Map.of(
                Throwable.class, List.of(throwable),
                CommandContext.class, List.of(context)
        ));

        if (throwable instanceof CommandException commandException) {
            parsedArgs.put(BadCommandResponse.class, List.of(commandException.getBadCommandResponse()));
            parsedArgs.put(throwable.getClass(), List.of(throwable));
        }

        ArgumentContext argumentContext = new ArgumentContext(commandName, args, sender, parsedArgs);
        List<Object> parameters = new ArrayList<>(handleExceptionVariant.argumentIndexList().stream()
                .<Object>map((argumentIndex -> argumentIndex.get(argumentContext)))
                .toList());

        parameters.add(0, handleExceptionVariant.node());

        Object output;
        try {
            output = handleExceptionVariant.method().invokeWithArguments(parameters);
        } catch (Throwable e) {
            Dispensers.dispense(e);
            return false; // never going to reach this place
        }

        if (output != null && output.getClass().equals(Boolean.class))
            return (boolean) output;

        return true;
    }

    private ArgumentContext createArgumentContext(CommandContextImpl context) {
        Map<Class<?>, List<Object>> map = new HashMap<>(context.parsedArgs());

        map.put(CommandContext.class, List.of(context));
        return new ArgumentContext(
                context.commandName(),
                context.args(),
                context.sender(),
                Collections.unmodifiableMap(map)
        );
    }

    private boolean invoke(CommandContextImpl context, Sender sender, RegisteredVariant registeredVariant) {
        List<Object> parameters = new ArrayList<>(registeredVariant.argumentIndexList().stream()
                .<Object>map((argumentIndex -> argumentIndex.get(createArgumentContext(context))))
                .toList());

        parameters.add(0, registeredVariant.node());

        for (int i = 0; i < registeredVariant.parameters().length; i++) {
            Object obj = parameters.get(i + 1); // first element is class instance
            for (ArgumentRequirement argumentRequirement : registeredVariant.parameters()[i].argumentRequirements()) {
                if (!argumentRequirement.meetsRequirement(sender, context, obj))
                    return false;
            }
        }

        Object output;
        try {
            output = registeredVariant.method().invokeWithArguments(parameters);
        } catch (Throwable e) {
            Dispensers.dispense(e);
            return false; // never going to reach this place
        }

        if (output != null && output.getClass().equals(Boolean.class))
            return (boolean) output;

        return true;
    }

    public void addCommand(CommandNode commandNode) {
        if (commandNode == null)
            return;

        Class<? extends CommandNode> c = commandNode.getClass();
        Command handler = c.getAnnotation(Command.class);
        if (handler == null)
            return;


        RegisteredCommand registeredCommand = commandMap.computeIfAbsent(handler.value().toLowerCase(), cmd -> new RegisteredCommand(this, cmd));
        registeredCommand.addNode(commandNode);

        for (String alias : handler.aliases()) {
            commandMap.computeIfAbsent(alias.toLowerCase(), cmd -> new RegisteredCommand(this, cmd))
                    .addNode(commandNode);

        }

        addCommand(commandNode, handler);
    }

    /**
     * Maps and processes a {@link CommandInfo} object based on the provided collection of {@code GenericNode} elements.
     *
     * @param info the original {@link CommandInfo} instance to be mapped or processed
     * @param nodes a collection of {@code GenericNode} elements that provide additional context or modifications
     * @return the resulting {@link CommandInfo} instance after applying the mapping or processing logic
     */
    @ApiStatus.AvailableSince("0.0.50")
    protected CommandInfo mappingCommandInfo(CommandInfo info, Collection<AnnotatedElement> nodes) {
        return info;
    }

    @ApiStatus.AvailableSince("0.0.39")
    public void addMetadataHandler(Function<Map<String, Object>, Set<Requirement>> metaDataHandler) {
        metadataHandlers.add(metaDataHandler);
    }

    /**
     * Add Virtual command with consumer that get called every time someone is running that command
     * @param virtualCommandDefinition virtual command to be added
     * @param callback function to be called each time the command has been run
     */
    @ApiStatus.AvailableSince("0.0.39")
    public void addVirtualCommand(VirtualCommandDefinition virtualCommandDefinition, Function<CommandContext, Boolean> callback) {
        addVirtualCommand(virtualCommandDefinition, callback, null);
    }

    /**
     * Add Virtual command with consumer that get called every time someone is running that command
     * @param virtualCommandDefinition virtual command to be added
     * @param callback function to be called each time the command has been run
     * @param fallbackParser fall back parser when couldn't find parser (will also log the missing parser as warning)
     */
    @ApiStatus.AvailableSince("0.0.41")
    public void addVirtualCommand(VirtualCommandDefinition virtualCommandDefinition, Function<CommandContext, Boolean> callback, ArgumentParser<?> fallbackParser) {
        if (virtualCommandDefinition == null || callback == null)
            return;

        commandMap.computeIfAbsent(virtualCommandDefinition.name(), cmd -> new RegisteredCommand(this, cmd))
                .addVirtualCommand(virtualCommandDefinition, callback, fallbackParser);

        for (String alias : virtualCommandDefinition.aliases())
            commandMap.computeIfAbsent(alias.toLowerCase(), cmd -> new RegisteredCommand(this, cmd))
                    .addVirtualCommand(virtualCommandDefinition, callback, fallbackParser);
    }

    public CommandInfo getCommandInfo(String commandName) {
        RegisteredCommand registeredCommand = commandMap.get(commandName.toLowerCase());
        if (registeredCommand == null)
            return null;

        return registeredCommand.getCommandInfo();
    }

    protected abstract void addCommand(CommandNode commandNode, Command command);

    public ArgumentMapper getArgumentMapper() {
        return argumentMapper;
    }

    public CommandLexer getCommandLexer() {
        return commandLexer;
    }

    /**
     * Get the priority of the keyword.
     * @return priority of the keyword
     */
    @ApiStatus.AvailableSince("0.0.51")
    public int getKeywordPriority() {
        return keywordPriority;
    }

    /**
     * Set the priority of the keyword.
     * @param keywordPriority priority of the keyword
     */
    @ApiStatus.AvailableSince("0.0.51")
    public void setKeywordPriority(int keywordPriority) {
        this.keywordPriority = keywordPriority;
    }

    /* package-private */ List<Function<Map<String, Object>, Set<Requirement>>> getMetadataHandlers() {
        return Collections.unmodifiableList(metadataHandlers);
    }

    @ApiStatus.Internal
    /* package-private */ Map<Class<? extends Annotation>, RequirementFactory> getExternalRequirementFactories() {
        return Collections.unmodifiableMap(externalRequirementFactories);
    }

    /**
     * Get logger for command manager
     * @return logger
     */
    @ApiStatus.AvailableSince("0.0.41")
    public Logger getLogger() {
        return logger;
    }
}

