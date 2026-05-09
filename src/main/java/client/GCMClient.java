package client;

import ocsf.client.AbstractClient;

/**
 * OCSF TCP client. §12 Stage A: raw TCP on LAN. Stage B: same framing can run over TLS
 * ({@link javax.net.ssl.SSLSocketFactory}) or a VPN without changing message payloads.
 */
public class GCMClient extends AbstractClient {

    public interface Listener {
        void onServerMessage(Object msg);
    }

    private Listener listener;

    public GCMClient(String host, int port) {
        super(host, port);
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    @Override
    protected void handleMessageFromServer(Object msg) {
        if (listener != null) listener.onServerMessage(msg);
    }
}
