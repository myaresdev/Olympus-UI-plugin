package com.myares.olympus.profile;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.users.HabboManager;
import com.eu.habbo.messages.rcon.RCONMessage;
import com.google.gson.Gson;

import java.util.Map;

/** RCON "userpreferences": stores `values` when sent, then answers the settings window of the user as JSON in the message. */
public class UserPreferencesCommand extends RCONMessage<UserPreferencesCommand.Request> {
    public UserPreferencesCommand() {
        super(Request.class);
    }

    @Override
    public void handle(Gson gson, Request json) {
        if (Emulator.getGameEnvironment().getHabboManager().getHabbo(json.user_id) == null
                && HabboManager.getOfflineHabboInfo(json.user_id) == null) {
            this.status = RCONMessage.HABBO_NOT_FOUND;
            this.message = "unknown user " + json.user_id;
            return;
        }

        if (json.values != null) UserPreferences.save(json.user_id, json.values);

        this.message = gson.toJson(UserPreferences.of(json.user_id));
    }

    static class Request {
        public int user_id = -1;
        public Map<String, Integer> values;
    }
}
