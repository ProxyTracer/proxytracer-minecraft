package com.proxytracer.bukkit;

import com.proxytracer.common.LoginDecision;
import com.proxytracer.common.ProxyTracerConfig;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;

import java.lang.reflect.Method;
import java.util.function.Consumer;

final class ProxyTracerLoginListener implements Listener {
    private final ProxyTracerPlugin plugin;

    ProxyTracerLoginListener(ProxyTracerPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Handles player connection verification asynchronously.
     * Note: AsyncPlayerPreLoginEvent is executed on Bukkit's Netty network threads,
     * completely off the main server tick thread. Blocking this thread waiting for the
     * API lookup has zero impact on server TPS (Ticks Per Second).
     * WARNING: Do not change this listener to run on synchronous events (like PlayerJoinEvent 
     * or PlayerLoginEvent) as doing so would block the main thread and cause TPS spikes.
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onAsyncPlayerPreLogin(AsyncPlayerPreLoginEvent event) {
        ProxyTracerConfig config = plugin.getProxyTracerConfig();
        String playerName = event.getName();
        String ip = plugin.getCheckService().resolveLoginIp(event.getAddress(), config);

        // Permission bypass is not reliably available at pre-login; name/IP whitelist covers ops testing.
        LoginDecision decision = plugin.getCheckService().checkLogin(playerName, ip, false, config);

        switch (decision.getOutcome()) {
            case DENY:
                event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_OTHER, decision.getKickMessage());
                if (decision.isApiError()) {
                    plugin.getDiscordNotifier().notifyError(playerName, ip, decision.getReason());
                    notifyAdmins(ChatColor.RED + "[ProxyTracer] Blocked " + playerName
                            + " because the API check failed.", config);
                } else {
                    plugin.getDiscordNotifier().notifyBlocked(playerName, ip, "block");
                    notifyAdmins(ChatColor.RED + "[ProxyTracer] Blocked " + playerName
                            + " from " + ip + " (proxy/VPN).", config);
                }
                break;
            case WARN:
                if (decision.isApiError()) {
                    plugin.getDiscordNotifier().notifyError(playerName, ip, decision.getReason());
                    notifyAdmins(ChatColor.YELLOW + "[ProxyTracer] API check failed for "
                            + playerName + " from " + ip + ".", config);
                } else {
                    plugin.getDiscordNotifier().notifyBlocked(playerName, ip, "warn");
                    notifyAdmins(ChatColor.YELLOW + "[ProxyTracer] " + playerName
                            + " joined from " + ip + " flagged as proxy/VPN.", config);
                }
                break;
            case ALLOW:
            default:
                if (decision.isApiError()) {
                    plugin.getDiscordNotifier().notifyError(playerName, ip, decision.getReason());
                    notifyAdmins(ChatColor.RED + "[ProxyTracer] API Error / Quota Exceeded for "
                            + playerName + " from " + ip + ".", config);
                } else if (decision.isProxy() && "proxy-log".equals(decision.getReason())) {
                    plugin.getDiscordNotifier().notifyBlocked(playerName, ip, "log");
                    notifyAdmins(ChatColor.AQUA + "[ProxyTracer] Logged: " + playerName
                            + " joined from " + ip + " flagged as proxy/VPN.", config);
                } else if (!decision.isProxy() && "clean".equals(decision.getReason())) {
                    plugin.getDiscordNotifier().notifyAllowed(playerName, ip);
                }
                break;
        }
    }

    private void notifyAdmins(String message, ProxyTracerConfig config) {
        if (!config.isNotifyInGame()) {
            return;
        }
        Runnable task = () -> {
            for (Player player : Bukkit.getOnlinePlayers()) {
                if (isStaff(player, config)) {
                    player.sendMessage(message);
                }
            }
        };
        if (!runFoliaGlobalTask(task)) {
            Bukkit.getScheduler().runTask(plugin, task);
        }
    }

    private boolean runFoliaGlobalTask(Runnable task) {
        try {
            Method getGlobalRegionScheduler = Bukkit.class.getMethod("getGlobalRegionScheduler");
            Object globalScheduler = getGlobalRegionScheduler.invoke(null);
            Method runMethod = globalScheduler.getClass().getMethod("run", org.bukkit.plugin.Plugin.class, Consumer.class);
            Consumer<Object> consumer = t -> task.run();
            runMethod.invoke(globalScheduler, plugin, consumer);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private boolean isStaff(Player player, ProxyTracerConfig config) {
        if (player.hasPermission(config.getNotifyPermission())
                || player.hasPermission(config.getAdminPermission())
                || player.isOp()) {
            return true;
        }
        String name = player.getName();
        if (name != null) {
            for (String staff : config.getNotifyStaffNames()) {
                if (name.equalsIgnoreCase(staff.trim())) {
                    return true;
                }
            }
        }
        return false;
    }
}
