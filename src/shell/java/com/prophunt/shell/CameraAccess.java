package com.prophunt.shell;

public interface CameraAccess {
    void prophunt$setPos(double x, double y, double z);
    void prophunt$setRotation(float yaw, float pitch);
    void prophunt$setThirdPerson(boolean thirdPerson);
}
