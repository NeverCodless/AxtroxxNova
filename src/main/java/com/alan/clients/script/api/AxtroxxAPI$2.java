package com.alan.clients.script.api;

import com.alan.clients.command.Command;
import com.alan.clients.script.api.wrapper.impl.ScriptCommand;
import java.util.concurrent.atomic.AtomicReference;

public class AxtroxxAPI$2 extends Command {
    final AtomicReference val$scriptCommandReference;

    AxtroxxAPI$2(AxtroxxAPI axtroxxAPI, String var2, String[] var3, AtomicReference atomicReference) {
        super(var2, var3);
        this.val$scriptCommandReference = atomicReference;
    }

    @Override
    public void execute(String[] var1) {
        ScriptCommand scriptcommand = (ScriptCommand)this.val$scriptCommandReference.get();
        if (scriptcommand != null) {
            scriptcommand.call("onExecute", var1);
        }
    }
}
