package com.rustdesk.rewrite.ui;

import javax.swing.SwingUtilities;

@FunctionalInterface
public interface UiDispatcher {
    void dispatch(Runnable action);

    static UiDispatcher immediate() {
        return Runnable::run;
    }

    static UiDispatcher swing() {
        return SwingUtilities::invokeLater;
    }
}
