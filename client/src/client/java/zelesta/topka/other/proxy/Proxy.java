package zelesta.topka.other.proxy;

import lombok.Getter;
import lombok.Setter;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
@Getter
@Setter
public class Proxy {
    private Type type = Type.SOCKS5;
    private String host = "";
    private int port;
    private String user = "";
    private String pass = "";
    private volatile Status status = Status.UNKNOWN;
    private volatile int ping = -1;
    private volatile boolean favorite;

    public Proxy() {
    }

    public Proxy(Type type, String host, int port, String user, String pass) {
        this.type = type;
        this.host = host;
        this.port = port;
        this.user = user;
        this.pass = pass;
    }

    public String key() {
        return this.type.name() + "|" + this.user + "|" + this.host + ":" + this.port;
    }

    public String label() {
        return this.host + ":" + this.port;
    }

    public boolean sameEndpoint(Proxy proxy) {
        return proxy != null
            && this.type == proxy.type
            && this.port == proxy.port
            && this.host.equalsIgnoreCase(proxy.host)
            && this.user.equals(proxy.user);
    }

    @Environment(EnvType.CLIENT)
    public static enum Status {
        UNKNOWN,
        CHECKING,
        OK,
        FAIL;
    }

    @Environment(EnvType.CLIENT)
    public static enum Type {
        SOCKS4,
        SOCKS5,
        HTTP;
    }
}
