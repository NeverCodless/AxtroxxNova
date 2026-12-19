package com.alan.clients.util.file.alt;

import com.alan.clients.util.account.localts.LocaltsConfig;
import com.alan.clients.util.file.FileManager;
import com.alan.clients.util.file.FileType;
import com.alan.clients.util.file.account.AccountFile;
import com.alan.clients.util.account.AltAccount;
import com.alan.clients.util.account.localts.LocaltsOrderStore;
import java.io.File;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class AltManager {
    public static final File ALT_DIRECTORY = new File(FileManager.DIRECTORY, "alts");
    // 账号列表会被后台登录线程遍历（MicrosoftCookieAuth），同时主线程在增删：普通 ArrayList 会并发 CME
    private final List<AltAccount> accounts = new CopyOnWriteArrayList<>();

    public AltManager() {
    }

    public void init() {
        if (!ALT_DIRECTORY.exists()) {
            ALT_DIRECTORY.mkdir();
        }

        LocaltsOrderStore.init();
        LocaltsConfig.init();
    }

    public AccountFile tj() {
        return new AccountFile(this.sK(), FileType.ACCOUNT);
    }

    public boolean tk() {
        return this.tj().te();
    }

    public boolean update() {
        return this.tj().write();
    }

    private File sK() {
        return new File(ALT_DIRECTORY, "alts.json");
    }

    public List<AltAccount> getAccounts() {
        return this.accounts;
    }
}
