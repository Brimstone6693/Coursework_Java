package ru.agenthub.web;

/** Строка переписки в песочнице (хранится в сессии — упрощение для курсовой). */
public class ChatMessage {

    private final String from;
    private final String text;
    private final String time;

    public ChatMessage(String from, String text, String time) {
        this.from = from;
        this.text = text;
        this.time = time;
    }

    public boolean isMine() {
        return "me".equals(from);
    }

    public String getText() {
        return text;
    }

    public String getTime() {
        return time;
    }
}
