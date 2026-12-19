package xyz.adrian_kilgour.serversieve;

import com.google.inject.Inject;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.velocitypowered.api.command.BrigadierCommand;
import com.velocitypowered.api.command.CommandSource;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.connection.DisconnectEvent;
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent;
import com.velocitypowered.api.plugin.Plugin;
import com.velocitypowered.api.plugin.annotation.DataDirectory;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.proxy.server.RegisteredServer;
import dev.dejvokep.boostedyaml.YamlDocument;
import dev.dejvokep.boostedyaml.dvs.versioning.BasicVersioning;
import dev.dejvokep.boostedyaml.route.Route;
import dev.dejvokep.boostedyaml.settings.dumper.DumperSettings;
import dev.dejvokep.boostedyaml.settings.general.GeneralSettings;
import dev.dejvokep.boostedyaml.settings.loader.LoaderSettings;
import dev.dejvokep.boostedyaml.settings.updater.UpdaterSettings;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Plugin(
        id = "serversieve",
        name = "ServerSieve",
        version = "1.0.0",
        description = "Simple Velocity /server replacement.",
        url = "https://github.com/AdrianJoeK/ServerSieve",
        authors = {"Adrian Joseph Kilgour"}
)
public class Main {
    static final String I = "serversieve";
    static final MiniMessage M = MiniMessage.miniMessage();
    final ProxyServer p;
    final Logger l;
    final Path d;
    final Map<UUID, Long> t = new ConcurrentHashMap<>();
    final Set<String> k = new HashSet<>();
    YamlDocument c, m;

    @Inject
    public Main(ProxyServer p, Logger l, @DataDirectory Path d) {
        this.p = p;
        this.l = l;
        this.d = d;
    }

    @Subscribe(priority = Short.MIN_VALUE)
    public void init(ProxyInitializeEvent e) throws IOException {
        load();
        sync();
        k.add("server");
        reg();
        p.getCommandManager().register(
                p.getCommandManager().metaBuilder(I).plugin(this).build(),
                new BrigadierCommand(BrigadierCommand.literalArgumentBuilder(I)
                        .requires(s -> s.hasPermission(I + ".command.reload"))
                        .then(BrigadierCommand.literalArgumentBuilder("reload").executes(x -> {
                            try {
                                c.reload();
                                m.reload();
                                sync();
                                reg();
                                prune(System.currentTimeMillis(), c.getLong("cooldown-seconds", 0L) * 1000L);
                                msg(x.getSource(), "reloaded", Placeholder.unparsed("count", String.valueOf(p.getAllServers().size())));
                            } catch (IOException q) {
                                l.error("Reload failed", q);
                            }
                            return 1;
                        }))));
    }

    @Subscribe
    public void quit(DisconnectEvent e) {
        if (c != null) prune(System.currentTimeMillis(), c.getLong("cooldown-seconds", 0L) * 1000L);
    }

    void prune(long e, long w) {
        if (w <= 0) t.clear();
        else t.values().removeIf(q -> e - q >= w);
    }

    void load() throws IOException {
        c = doc("config.yml");
        m = doc("messages.yml");
    }

    YamlDocument doc(String f) throws IOException {
        return YamlDocument.create(
                d.resolve(f).toFile(),
                getClass().getResourceAsStream("/" + f),
                GeneralSettings.DEFAULT,
                LoaderSettings.builder().setAutoUpdate(true).build(),
                DumperSettings.DEFAULT,
                UpdaterSettings.builder().setVersioning(new BasicVersioning("config-version")).build()
        );
    }

    void sync() throws IOException {
        var b = false;
        var r = new LinkedHashSet<>(c.getStringList("roles"));
        var f = c.getSection("new-server-defaults");
        if (f != null) r.addAll(f.getRoutesAsStrings(false));
        var a = new HashSet<String>();
        for (var o : srv()) {
            var n = o.getServerInfo().getName();
            a.add(n);
            if (!c.contains(Route.from("servers", n))) {
                c.set(Route.from("servers", n, "display-name"), n);
                for (var g : r) {
                    c.set(Route.from("servers", n, "roles", g, "visible"), c.getBoolean(Route.from("new-server-defaults", g, "visible"), false));
                    c.set(Route.from("servers", n, "roles", g, "join"), c.getBoolean(Route.from("new-server-defaults", g, "join"), false));
                }
                b = true;
            }
        }
        var x = c.getSection("servers");
        if (x != null)
            for (var n : x.getRoutesAsStrings(false))
                if (!a.contains(n)) l.warn("Configured server '{}' not found in Velocity, ignoring.", n);
        if (b) c.save();
    }

    List<RegisteredServer> srv() {
        var g = new HashMap<String, RegisteredServer>();
        for (var o : p.getAllServers()) g.put(o.getServerInfo().getName(), o);
        var v = new ArrayList<RegisteredServer>();
        var x = c.getSection("servers");
        if (x != null)
            for (var n : x.getRoutesAsStrings(false)) {
                var o = g.remove(n);
                if (o != null) v.add(o);
            }
        g.values().stream()
                .sorted(Comparator.comparing(o -> o.getServerInfo().getName(), String.CASE_INSENSITIVE_ORDER))
                .forEach(v::add);
        return v;
    }

    void reg() {
        k.forEach(p.getCommandManager()::unregister);
        k.clear();
        var a = c.getStringList("aliases").stream()
                .map(x -> x.toLowerCase(Locale.ROOT))
                .filter(x -> !x.isBlank() && !x.equals("server") && !x.equals(I))
                .distinct().toArray(String[]::new);
        var h = c.getBoolean("hide-command-if-no-access", false);
        p.getCommandManager().register(
                p.getCommandManager().metaBuilder("server").aliases(a).plugin(this).build(),
                new BrigadierCommand(BrigadierCommand.literalArgumentBuilder("server")
                        .requires(s -> !h || !(s instanceof Player u) || any(u))
                        .executes(x -> { list(x.getSource()); return 1; })
                        .then(BrigadierCommand.requiredArgumentBuilder("target", StringArgumentType.greedyString())
                                .suggests((x, b) -> {
                                    if (x.getSource() instanceof Player u)
                                        for (var o : srv()) {
                                            var n = o.getServerInfo().getName();
                                            if (vis(u, n) && n.toLowerCase(Locale.ROOT).startsWith(b.getRemainingLowerCase())) b.suggest(n);
                                        }
                                    return b.buildFuture();
                                })
                                .executes(x -> { go(x.getSource(), StringArgumentType.getString(x, "target")); return 1; }))));
        k.add("server");
        Collections.addAll(k, a);
        if (c.getBoolean("register-server-shortcuts", false))
            for (var o : srv()) {
                var n = o.getServerInfo().getName();
                var w = n.toLowerCase(Locale.ROOT);
                if (!w.equals(I) && k.add(w))
                    p.getCommandManager().register(
                            p.getCommandManager().metaBuilder(w).plugin(this).build(),
                            new BrigadierCommand(BrigadierCommand.literalArgumentBuilder(w)
                                    .requires(s -> !(s instanceof Player u) || vis(u, n) || join(u, n))
                                    .executes(x -> { go(x.getSource(), n); return 1; })));
            }
    }

    boolean has(CommandSource s, String n, String f) {
        for (var r : c.getStringList("roles"))
            if (s.hasPermission(I + ".role." + r) && c.getBoolean(Route.from("servers", n, "roles", r, f), false)) return true;
        return false;
    }

    boolean vis(CommandSource s, String n) { return has(s, n, "visible"); }
    boolean join(CommandSource s, String n) { return has(s, n, "join"); }
    boolean any(Player u) { return p.getAllServers().stream().map(o -> o.getServerInfo().getName()).anyMatch(n -> vis(u, n) || join(u, n)); }

    String dn(String n) {
        var v = c.getString(Route.from("servers", n, "display-name"));
        return v == null || v.isBlank() ? n : v;
    }

    void list(CommandSource s) {
        if (!(s instanceof Player u)) { msg(s, "player-only"); return; }
        var q = u.getCurrentServer().map(x -> x.getServerInfo().getName()).orElse("");
        var v = new ArrayList<Component>();
        for (var o : srv()) {
            var n = o.getServerInfo().getName();
            if (!vis(u, n)) continue;
            var g = m.getString(n.equals(q) ? "list-entry-current" : "list-entry", "").replace("<name>", n);
            v.add(M.deserialize(g, Placeholder.component("display", M.deserialize(dn(n))), Placeholder.unparsed("count", String.valueOf(o.getPlayersConnected().size()))));
        }
        if (v.isEmpty()) { msg(u, "no-servers"); return; }
        msg(u, "list-header");
        u.sendMessage(Component.join(JoinConfiguration.separator(M.deserialize(m.getString("list-separator", ", "))), v));
    }

    void go(CommandSource s, String a) {
        if (!(s instanceof Player u)) { msg(s, "player-only"); return; }
        RegisteredServer o = null;
        for (var x : p.getAllServers()) if (x.getServerInfo().getName().equalsIgnoreCase(a)) { o = x; break; }
        if (o == null || !join(u, o.getServerInfo().getName())) {
            msg(u, "not-found", Placeholder.unparsed("input", a));
            list(u);
            return;
        }
        var n = o.getServerInfo().getName();
        var y = Placeholder.component("display", M.deserialize(dn(n)));
        if (u.getCurrentServer().map(x -> x.getServerInfo().getName().equals(n)).orElse(false)) {
            msg(u, "already-connected", y);
            return;
        }
        var w = c.getLong("cooldown-seconds", 0L) * 1000L;
        var j = w > 0 && !u.hasPermission(I + ".bypass.cooldown");
        var e = System.currentTimeMillis();
        if (j) {
            prune(e, w);
            var b = t.get(u.getUniqueId());
            if (b != null && e - b < w) {
                msg(u, "cooldown", Placeholder.unparsed("seconds", String.valueOf((w - (e - b) + 999) / 1000)));
                return;
            }
            t.put(u.getUniqueId(), e);
        }
        msg(u, "connecting", y);
        var z = u.createConnectionRequest(o).connectWithIndication();
        if (j) z.whenComplete((v, q) -> { if (!Boolean.TRUE.equals(v)) t.remove(u.getUniqueId(), e); });
    }

    void msg(CommandSource s, String f, TagResolver... r) {
        var v = m.getString(f, "");
        if (!v.isBlank()) s.sendMessage(M.deserialize(v, r));
    }
}