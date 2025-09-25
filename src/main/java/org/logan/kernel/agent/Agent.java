package org.logan.kernel.agent;

public interface Agent {
    String getId();
    String getType();

    default void onStart() {}
    default void onStop() {}
}
