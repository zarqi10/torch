package com.touchbridge.app;

interface IPrivilegedInput {
    boolean ping();
    boolean injectMotionDown(int pointerId, float x, float y, long downTime, long eventTime);
    boolean injectMotionMove(int pointerId, float x, float y, long downTime, long eventTime);
    boolean injectMotionUp(int pointerId, float x, float y, long downTime, long eventTime);
    boolean injectMultiTouch(
        int action,
        int actionIndex,
        in int[] pointerIds,
        in float[] xs,
        in float[] ys,
        long downTime,
        long eventTime
    );
    boolean executeShellCommand(String command);
    boolean startAxisMonitor();
    void stopAxisMonitor();
    float[] latestAxes();
}
