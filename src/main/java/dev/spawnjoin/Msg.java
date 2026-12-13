package dev.spawnjoin;

import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import java.util.Map;

public final class Msg {
    private final FileConfiguration c;
    private static final Map<String,String> VI=Map.ofEntries(
            Map.entry("messages.prefix","&8[&bSpawnJoin&8]&r "),
            Map.entry("messages.no-permission","&cBạn không có quyền."),
            Map.entry("messages.reloaded","&aĐã tải lại cấu hình."),
            Map.entry("messages.back-disabled","&cLệnh /back đang tắt."),
            Map.entry("messages.player-not-found","&cKhông tìm thấy người chơi: {player}"),
            Map.entry("messages.player-only","&cLệnh này chỉ dành cho người chơi."),
            Map.entry("messages.usage","&e/spawnjoin <reload|setlobby|lobby|info|debug>"),
            Map.entry("messages.lobby-missing","&cKhông tìm thấy world lobby đã tải."),
            Map.entry("messages.lobby-set","&aĐã lưu vị trí lobby."),
            Map.entry("messages.debug-on","&aĐã bật debug."),
            Map.entry("messages.debug-off","&7Đã tắt debug."),
            Map.entry("messages.info-version","&bSpawnJoin &7phiên bản {version}"),
            Map.entry("messages.info-lobby","&7Lobby: &f{world} &7| mức can thiệp: &f{level}"),
            Map.entry("messages.info-monitor","&7Proxy: &f{proxy} &7| giám sát proxy: &f{proxyMonitor} &7| kiểm tra đăng nhập: &f{authChecks}"),
             Map.entry("messages.info-back-points","&7Điểm /back đã lưu: &f{count}"),
             Map.entry("join.quit-back-notice.message","&aBạn có điểm /back đã lưu. Sau khi đăng nhập, dùng &f/back&a để quay lại."),
             Map.entry("respawn.back-notice.message","&aBạn vừa chết. Dùng &f/back&a để quay lại vị trí vừa chết."),
             Map.entry("back.messages.success","&aĐã quay lại vị trí đã lưu."),
            Map.entry("back.messages.none","&cKhông có vị trí nào để quay lại."),
            Map.entry("back.messages.not-logged-in","&cBạn cần đăng nhập trước khi dùng /back."),
            Map.entry("back.messages.cooldown","&cVui lòng chờ {seconds} giây trước khi dùng /back."),
            Map.entry("back.messages.moved","&cBạn đã di chuyển; /back đã bị huỷ."),
            Map.entry("back.messages.damaged","&cBạn bị sát thương; /back đã bị huỷ."),
            Map.entry("back.messages.warmup","&eSẽ quay lại sau &f{seconds}&e giây..."),
            Map.entry("join.first-join-message","&bChào mừng &f{player}&b!"),
            Map.entry("respawn.message","&7Bạn đã hồi sinh tại lobby. Dùng &f/back&7 để quay lại vị trí trước đó.")
    );
    public Msg(FileConfiguration c) { this.c=c; }
    public String text(String key,Object... pairs) {
        String v="vi".equalsIgnoreCase(c.getString("language","vi"))?VI.get(key):null;
        if(v==null)v=c.getString(key);
        if(v==null) v=c.getString("back.messages."+key, key);
        for(int i=0;i+1<pairs.length;i+=2) v=v.replace("{" + pairs[i] + "}",String.valueOf(pairs[i+1]));
        return ChatColor.translateAlternateColorCodes('&',v);
    }
    public void send(CommandSender s,String key,Object... pairs) { s.sendMessage(text("messages.prefix")+text(key,pairs)); }
    public void back(CommandSender s,String key,Object... pairs) { s.sendMessage(text("messages.prefix")+text("back.messages."+key,pairs)); }
    public void line(CommandSender s,String message) { s.sendMessage(ChatColor.translateAlternateColorCodes('&',message)); }
}
