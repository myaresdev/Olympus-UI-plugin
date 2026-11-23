package com.myares.olympus.battlepass;

import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;

import java.util.ArrayList;
import java.util.List;

/** The editor sends the season's full task list in display order, each task with its levels. */
public class SaveBattlePassTasksEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 1000;
    }

    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();
        if (habbo == null || !habbo.hasPermission(BattlePassManager.PERMISSION_MANAGE)) return;

        int seasonId = this.packet.readInt();
        int count = this.packet.readInt();
        if (count < 0 || count > BattlePassEdits.MAX_TASKS) {
            BattlePassManager.get().finishEdit(habbo, false);
            return;
        }

        List<BattlePassEdits.Task> edits = new ArrayList<>();
        List<Integer> ids = new ArrayList<>();
        boolean valid = true;

        for (int i = 0; i < count; i++) {
            int id = this.packet.readInt();
            String type = this.packet.readString();
            String title = this.packet.readString();
            String description = this.packet.readString();
            int levelCount = this.packet.readInt();
            if (levelCount < 0 || levelCount > BattlePassEdits.MAX_TASK_LEVELS) {
                BattlePassManager.get().finishEdit(habbo, false);
                return;
            }

            List<BattlePassTask.Level> levels = new ArrayList<>();

            for (int j = 0; j < levelCount; j++) {
                int goal = this.packet.readInt();
                int points = this.packet.readInt();

                levels.add(new BattlePassTask.Level(goal, points));
            }

            BattlePassEdits.Task edit = BattlePassEdits.task(id, type, title, description, levels);

            if (edit == null) {
                valid = false;
            } else {
                edits.add(edit);
                ids.add(edit.id);
            }
        }

        BattlePassManager.get().finishEdit(habbo, valid && BattlePassEdits.distinctIds(ids) && BattlePassStore.saveTasks(seasonId, edits));
    }
}
