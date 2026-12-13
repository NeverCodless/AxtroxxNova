package com.alan.clients.command.impl;

import com.alan.clients.command.Command;
import com.alan.clients.util.chat.ChatUtil;

public final class Say extends Command {
    public Say() {
        super("command.say.description", "say", "chat");
    }

    @Override
    public void execute(String[] var1) {
        if (var1.length <= 1) {
            this.error(String.format(".%s <message>", var1[0]));
        } else {
            // var1[0] 是命令名（say/chat），长度不固定；之前硬切前 3 个字符，
            // 用 4 字符别名 "chat" 时会把消息首字母吞掉
            StringBuilder message = new StringBuilder();
            for (int i = 1; i < var1.length; i++) {
                if (message.length() > 0) {
                    message.append(' ');
                }
                message.append(var1[i]);
            }
            ChatUtil.send(message.toString().trim());
            ChatUtil.b("command.say.sent");
        }
    }
}
