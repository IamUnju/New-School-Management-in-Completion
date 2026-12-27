package com.schoolmanagement.communications.application.port;

import java.util.Map;
import java.util.UUID;

/** communications.communication_preferences: a user may turn a notification type off for a channel. */
public interface CommunicationPreferences {

    boolean allows(UUID userId, String channel, String notificationType);

    /** Saved choices of the user for the channel (type → enabled); types without a row are enabled. */
    Map<String, Boolean> choices(UUID userId, String channel);

    void set(UUID userId, String channel, String notificationType, boolean enabled);
}
