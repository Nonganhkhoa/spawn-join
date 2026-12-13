package dev.spawnjoin;

import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;

public final class Msg {
    private final FileConfiguration c;
    public Msg(FileConfiguration c) { this.c=c; }
    public String text(String key,Object... pairs) {
        String v=c.getString(key);
        if(v==null) v=c.getString("back.messages."+key, key);
        for(int i=0;i+1<pairs.length;i+=2) v=v.replace("{" + pairs[i] + "}",String.valueOf(pairs[i+1]));
        return ChatColor.translateAlternateColorCodes('&',v);
    }
    public void send(CommandSender s,String key,Object... pairs) { s.sendMessage(text("messages.prefix")+text(key,pairs)); }
    public void back(CommandSender s,String key,Object... pairs) { s.sendMessage(text("messages.prefix")+text("back.messages."+key,pairs)); }
    public void line(CommandSender s,String message) { s.sendMessage(ChatColor.translateAlternateColorCodes('&',message)); }
}
