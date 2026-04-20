package com.example.demo;

import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.value.ValueChangeMode;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.signals.Signal;
import com.vaadin.flow.signals.local.ValueSignal;
import com.vaadin.flow.signals.shared.SharedListSignal;

@Route("")
public class MainView extends VerticalLayout {

    private final ValueSignal<String> newTaskSignal = new ValueSignal<>("");

    // Should really be in a separate singleton service bean
    private static final SharedListSignal<Todo> todos = new SharedListSignal<>(Todo.class);

    public MainView(TodoRepo repo) {
        // Initialization should really be handled in a singleton service bean
        if (todos.peek().isEmpty()) {
            repo.findAll().forEach(todos::insertLast);
        }

        TextField addTaskField = new TextField("Task");
        addTaskField.setValueChangeMode(ValueChangeMode.EAGER);
        addTaskField.bindValue(newTaskSignal, newTaskSignal::set);

        Button addTaskButton = new Button("Add");
        addTaskButton.addClickListener(event -> {
            Todo todo = new Todo();
            todo.setTask(newTaskSignal.peek());

            todo = repo.save(todo);
            todos.insertLast(todo);

            newTaskSignal.set("");
        });
        addTaskButton.addClickShortcut(Key.ENTER).listenOn(addTaskField);
        addTaskButton.bindEnabled(() -> !newTaskSignal.get().isBlank());

        HorizontalLayout addLayout = new HorizontalLayout(addTaskField, addTaskButton);
        addLayout.setAlignItems(Alignment.BASELINE);

        VerticalLayout todosLayout = new VerticalLayout();
        todosLayout.bindChildren(todos, todoSignal -> {
            ValueSignal<Boolean> editing = new ValueSignal<>(false);

            Signal<String> taskSignal = todoSignal.map(Todo::getTask);
            Signal<Boolean> doneSignal = todoSignal.map(Todo::isDone);

            Checkbox doneBox = new Checkbox();
            doneBox.bindValue(doneSignal, done -> {
                todoSignal.update(todo -> {
                    todo.setDone(done);
                    return repo.save(todo);
                });
            });

            TextField taskField = new TextField();
            taskField.bindValue(taskSignal, task -> {
                todoSignal.update(todo -> {
                    todo.setTask(task);
                    return repo.save(todo);
                });
            });
            taskField.addBlurListener(event -> editing.set(false));
            taskField.addKeyDownListener(Key.ESCAPE, event -> editing.set(false));
            taskField.bindVisible(editing);

            Span taskSpan = new Span(taskSignal);
            taskSpan.addDoubleClickListener(event -> {
                editing.set(true);
                taskField.focus();
            });
            taskSpan.getStyle().bind("text-decoration", () -> doneSignal.get() ? "line-through" : null);
            taskSpan.bindVisible(Signal.not(editing));

            Button removeButton = new Button(VaadinIcon.TRASH.create());
            removeButton.addClickListener(event -> {
                repo.delete(todoSignal.peek());
                todos.remove(todoSignal);
            });
            removeButton.addThemeVariants(ButtonVariant.SMALL, ButtonVariant.TERTIARY);

            HorizontalLayout layout = new HorizontalLayout(doneBox, taskField, taskSpan, removeButton);
            layout.setAlignItems(Alignment.BASELINE);
            return layout;
        });

        Span summary = new Span(() -> "Remaining tasks: " + todos.getValues().filter(todo -> !todo.isDone()).count());

        add(addLayout, todosLayout, summary);
    }
}
