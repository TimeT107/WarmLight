package com.limelight;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.net.UnknownHostException;

import com.limelight.binding.PlatformBinding;
import com.limelight.binding.crypto.AndroidCryptoProvider;
import com.limelight.computers.ComputerManagerListener;
import com.limelight.computers.ComputerManagerService;
import com.limelight.grid.assets.DiskAssetLoader;
import com.limelight.nvstream.http.ComputerDetails;
import com.limelight.nvstream.http.NvApp;
import com.limelight.nvstream.http.NvHTTP;
import com.limelight.nvstream.http.PairingManager;
import com.limelight.nvstream.http.PairingManager.PairState;
import com.limelight.nvstream.wol.WakeOnLanSender;
import com.limelight.preferences.AddComputerManually;
import com.limelight.preferences.GlPreferences;
import com.limelight.preferences.PreferenceConfiguration;
import com.limelight.preferences.StreamSettings;
import com.limelight.ui.pc.PcActions;
import com.limelight.ui.pc.PcDetailsDialog;
import com.limelight.ui.pc.PcScreenHost;
import com.limelight.ui.pc.PcUiState;
import com.limelight.utils.Dialog;
import com.limelight.utils.HelpLauncher;
import com.limelight.utils.ServerHelper;
import com.limelight.utils.ShortcutHelper;
import com.limelight.utils.StreamThumbnailStore;
import com.limelight.utils.UiHelper;

import androidx.activity.ComponentActivity;

import android.app.ActivityManager;
import android.app.Service;
import android.content.ComponentName;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.net.VpnService;
import android.opengl.GLSurfaceView;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.preference.PreferenceManager;
import android.widget.Toast;

import org.xmlpull.v1.XmlPullParserException;

import java.util.HashMap;
import java.util.Map;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

public class PcView extends ComponentActivity implements PcActions {
    private final PcUiState uiState = new PcUiState();
    private final Map<String, ComputerDetails> detailsMap = new HashMap<>();
    private ShortcutHelper shortcutHelper;
    private ComputerManagerService.ComputerManagerBinder managerBinder;
    private boolean freezeUpdates, runningPolling, inForeground, completeOnCreateCalled;
    private boolean tailscaleAutoStartAttempted;
    private final Handler tailscaleHandler = new Handler(Looper.getMainLooper());
    private final Runnable tailscaleUpdater = new Runnable() {
        @Override
        public void run() {
            Thread thread = new Thread(new Runnable() {
                @Override
                public void run() {
                    java.util.List<com.tailscale.ipn.TailscalePeer> peers;
                    try {
                        peers = com.tailscale.ipn.TailscaleBridge.getPeers();
                    }
                    catch (Throwable t) {
                        peers = java.util.Collections.emptyList();
                    }
                    final java.util.List<com.tailscale.ipn.TailscalePeer> result = peers;
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            uiState.setTailscalePeers(result);
                            uiState.setTailscaleEnabled(
                                    com.tailscale.ipn.TailscaleBridge.isVpnRunning(PcView.this));
                        }
                    });
                }
            });
            thread.setDaemon(true);
            thread.start();
            tailscaleHandler.postDelayed(this, 15000);
        }
    };
    private final ServiceConnection serviceConnection = new ServiceConnection() {
        public void onServiceConnected(ComponentName className, IBinder binder) {
            final ComputerManagerService.ComputerManagerBinder localBinder =
                    ((ComputerManagerService.ComputerManagerBinder)binder);

            // Wait in a separate thread to avoid stalling the UI
            new Thread() {
                @Override
                public void run() {
                    // Wait for the binder to be ready
                    localBinder.waitForReady();

                    // Now make the binder visible
                    managerBinder = localBinder;

                    // Start updates
                    startComputerUpdates();

                    // Force a keypair to be generated early to avoid discovery delays
                    new AndroidCryptoProvider(PcView.this).getClientCertificate();
                }
            }.start();
        }

        public void onServiceDisconnected(ComponentName className) {
            managerBinder = null;
        }
    };

    private final static int PAIR_ID = 2;
    private final static int UNPAIR_ID = 3;
    private final static int WOL_ID = 4;
    private final static int DELETE_ID = 5;
    private final static int RESUME_ID = 6;
    private final static int QUIT_ID = 7;
    private final static int VIEW_DETAILS_ID = 8;
    private final static int FULL_APP_LIST_ID = 9;
    private final static int TEST_NETWORK_ID = 10;
    private final static int GAMESTREAM_EOL_ID = 11;

    private void initializeViews() {
        setContentView(PcScreenHost.create(this, uiState, this));

        UiHelper.notifyNewRootView(this);

        // Allow floating expanded PiP overlays while browsing PCs
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            setShouldDockBigOverlays(false);
        }

        // Set default preferences if we've never been run
        PreferenceManager.setDefaultValues(this, R.xml.preferences, false);

        // Stop showing the discovery spinner when nothing has been found for a while
        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override
            public void run() {
                if (uiState.getItems().isEmpty()) {
                    uiState.setSearching(false);
                }
            }
        }, 8000);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Assume we're in the foreground when created to avoid a race
        // between binding to CMS and onResume()
        inForeground = true;

        // Create a GLSurfaceView to fetch GLRenderer unless we have
        // a cached result already.
        final GlPreferences glPrefs = GlPreferences.readPreferences(this);
        if (!glPrefs.savedFingerprint.equals(Build.FINGERPRINT) || glPrefs.glRenderer.isEmpty()) {
            GLSurfaceView surfaceView = new GLSurfaceView(this);
            surfaceView.setRenderer(new GLSurfaceView.Renderer() {
                @Override
                public void onSurfaceCreated(GL10 gl10, EGLConfig eglConfig) {
                    // Save the GLRenderer string so we don't need to do this next time
                    glPrefs.glRenderer = gl10.glGetString(GL10.GL_RENDERER);
                    glPrefs.savedFingerprint = Build.FINGERPRINT;
                    glPrefs.writePreferences();

                    LimeLog.info("Fetched GL Renderer: " + glPrefs.glRenderer);

                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            completeOnCreate();
                        }
                    });
                }

                @Override
                public void onSurfaceChanged(GL10 gl10, int i, int i1) {
                }

                @Override
                public void onDrawFrame(GL10 gl10) {
                }
            });
            setContentView(surfaceView);
        }
        else {
            LimeLog.info("Cached GL Renderer: " + glPrefs.glRenderer);
            completeOnCreate();
        }

        // Show the first-run guide once, before the user starts adding PCs
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(this);
        if (!prefs.getBoolean(com.limelight.ui.onboarding.OnboardingActivity.KEY_ONBOARDING_DONE, false)) {
            startActivity(new Intent(this, com.limelight.ui.onboarding.OnboardingActivity.class));
        } else {
            maybeAutoStartTailscale();
        }
    }

    private void maybeAutoStartTailscale() {
        if (tailscaleAutoStartAttempted) {
            return;
        }
        tailscaleAutoStartAttempted = true;

        if (!PreferenceManager.getDefaultSharedPreferences(this)
                .getBoolean(com.limelight.ui.onboarding.OnboardingActivity.KEY_TAILSCALE_ENABLED, false)) {
            return;
        }

        try {
            // Starting a VPN needs a one-time system consent. If it was never granted,
            // it cannot be enabled silently, so leave that to the Tailscale screen.
            if (VpnService.prepare(this) != null) {
                return;
            }
            com.tailscale.ipn.TailscaleBridge.startVpn();
        } catch (Throwable ignored) {
        }
    }

    private void completeOnCreate() {
        completeOnCreateCalled = true;

        shortcutHelper = new ShortcutHelper(this);

        UiHelper.setLocale(this);

        // Bind to the computer manager service
        bindService(new Intent(PcView.this, ComputerManagerService.class), serviceConnection,
                Service.BIND_AUTO_CREATE);

        initializeViews();
    }

    private void startComputerUpdates() {
        // Only allow polling to start if we're bound to CMS, polling is not already running,
        // and our activity is in the foreground.
        if (managerBinder != null && !runningPolling && inForeground) {
            freezeUpdates = false;
            managerBinder.startPolling(new ComputerManagerListener() {
                @Override
                public void notifyComputerUpdated(final ComputerDetails details) {
                    if (!freezeUpdates) {
                        PcView.this.runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                updateComputer(details);
                            }
                        });

                        // Add a launcher shortcut for this PC (off the main thread to prevent ANRs)
                        if (details.pairState == PairState.PAIRED) {
                            shortcutHelper.createAppViewShortcutForOnlineHost(details);
                        }
                    }
                }
            });
            runningPolling = true;
        }
    }

    private void stopComputerUpdates(boolean wait) {
        if (managerBinder != null) {
            if (!runningPolling) {
                return;
            }

            freezeUpdates = true;

            managerBinder.stopPolling();

            if (wait) {
                managerBinder.waitForPollingStopped();
            }

            runningPolling = false;
        }
    }

    @Override
    public void onDestroy() {
        super.onDestroy();

        if (managerBinder != null) {
            unbindService(serviceConnection);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();

        // Display a decoder crash notification if we've returned after a crash
        UiHelper.showDecoderCrashDialog(this);

        inForeground = true;
        startComputerUpdates();

        tailscaleHandler.removeCallbacks(tailscaleUpdater);
        tailscaleHandler.post(tailscaleUpdater);

        // Pick up thumbnails that were saved while the stream was in the foreground
        for (ComputerDetails details : new HashMap<>(detailsMap).values()) {
            updateComputer(details);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();

        inForeground = false;
        stopComputerUpdates(false);
        tailscaleHandler.removeCallbacks(tailscaleUpdater);
    }

    @Override
    protected void onStop() {
        super.onStop();

        Dialog.closeDialogs();
    }

    private ComputerDetails getComputer(String uuid) {
        return detailsMap.get(uuid);
    }

    @Override
    public void onOpenSettings() {
        startActivity(new Intent(this, StreamSettings.class));
    }

    @Override
    public void onOpenHelp() {
        HelpLauncher.launchSetupGuide(this);
    }

    @Override
    public void onOpenTailscale() {
        // Opening the Tailscale screen marks it as enabled, so the next launch
        // can bring the tunnel up automatically.
        PreferenceManager.getDefaultSharedPreferences(this)
                .edit()
                .putBoolean(com.limelight.ui.onboarding.OnboardingActivity.KEY_TAILSCALE_ENABLED, true)
                .apply();
        startActivity(new Intent(this, com.tailscale.ipn.MainActivity.class));
    }

    @Override
    public void onToggleTailscale() {
        boolean running = com.tailscale.ipn.TailscaleBridge.isVpnRunning(this);
        PreferenceManager.getDefaultSharedPreferences(this)
                .edit()
                .putBoolean(com.limelight.ui.onboarding.OnboardingActivity.KEY_TAILSCALE_ENABLED, !running)
                .apply();

        if (running) {
            com.tailscale.ipn.TailscaleBridge.stopVpn();
            uiState.setTailscaleEnabled(false);
            // 停止需要一点时间，稍后再取一次真实状态
            tailscaleHandler.postDelayed(tailscaleUpdater, 2000);
            return;
        }

        // The first start requires the system VPN consent dialog.
        if (android.net.VpnService.prepare(this) != null) {
            onOpenTailscale();
            return;
        }

        com.tailscale.ipn.TailscaleBridge.startVpn();
        uiState.setTailscaleEnabled(true);
        // 启动可能失败（如前台服务限制），用真实状态纠正
        tailscaleHandler.postDelayed(tailscaleUpdater, 2500);
    }

    @Override
    public void onOpenFileTransfer() {
        startActivity(new Intent(this, com.limelight.ui.filetransfer.FileTransferActivity.class));
    }

    @Override
    public void onOpenFiles(String uuid) {
        ComputerDetails details = detailsMap.get(uuid);
        if (details == null) {
            return;
        }
        String host = null;
        if (details.activeAddress != null) host = details.activeAddress.address;
        if (host == null && details.localAddress != null) host = details.localAddress.address;
        if (host == null && details.remoteAddress != null) host = details.remoteAddress.address;
        if (host == null && details.manualAddress != null) host = details.manualAddress.address;
        if (host == null || host.isEmpty()) {
            return;
        }
        Intent intent = new Intent(this, com.limelight.ui.filetransfer.HttpBrowserActivity.class);
        intent.putExtra(com.limelight.ui.filetransfer.HttpBrowserActivity.EXTRA_HOST, host);
        intent.putExtra(com.limelight.ui.filetransfer.HttpBrowserActivity.EXTRA_NAME, details.name);
        startActivity(intent);
    }

    @Override
    public void onOpenFilesByHost(String host, String name) {
        if (host == null || host.isEmpty()) {
            return;
        }
        Intent intent = new Intent(this, com.limelight.ui.filetransfer.HttpBrowserActivity.class);
        intent.putExtra(com.limelight.ui.filetransfer.HttpBrowserActivity.EXTRA_HOST, host);
        intent.putExtra(com.limelight.ui.filetransfer.HttpBrowserActivity.EXTRA_NAME, name);
        startActivity(intent);
    }

    @Override
    public void onAddHost() {
        startActivity(new Intent(this, AddComputerManually.class));
    }

    @Override
    public void onPair(String uuid) {
        ComputerDetails details = getComputer(uuid);
        if (details != null) {
            doPair(details);
        }
    }

    @Override
    public void onUnpair(String uuid) {
        ComputerDetails details = getComputer(uuid);
        if (details != null) {
            doUnpair(details);
        }
    }

    @Override
    public void onWakeOnLan(String uuid) {
        ComputerDetails details = getComputer(uuid);
        if (details != null) {
            doWakeOnLan(details);
        }
    }

    @Override
    public void onDelete(final String uuid) {
        final ComputerDetails details = getComputer(uuid);
        if (details == null) {
            return;
        }
        UiHelper.displayDeletePcConfirmationDialog(this, details, new Runnable() {
            @Override
            public void run() {
                if (managerBinder == null) {
                    Toast.makeText(PcView.this, getResources().getString(R.string.error_manager_not_running), Toast.LENGTH_LONG).show();
                    return;
                }
                removeComputer(details);
            }
        }, null);
    }

    @Override
    public void onResume(String uuid) {
        ComputerDetails details = getComputer(uuid);
        if (details == null) {
            return;
        }
        if (managerBinder == null) {
            Toast.makeText(PcView.this, getResources().getString(R.string.error_manager_not_running), Toast.LENGTH_LONG).show();
            return;
        }
        ServerHelper.doStart(this, new NvApp("app", details.runningGameId, false), details, managerBinder);
    }

    @Override
    public void onQuit(String uuid) {
        final ComputerDetails details = getComputer(uuid);
        if (details == null) {
            return;
        }
        UiHelper.displayQuitConfirmationDialog(this, new Runnable() {
            @Override
            public void run() {
                if (managerBinder == null) {
                    Toast.makeText(PcView.this, getResources().getString(R.string.error_manager_not_running), Toast.LENGTH_LONG).show();
                    return;
                }
                ServerHelper.doQuit(PcView.this, details, new NvApp("app", 0, false), managerBinder, null);
            }
        }, null);
    }

    @Override
    public void onOpenMouseMode(String uuid) {
        ComputerDetails details = getComputer(uuid);
        if (details == null) {
            return;
        }
        if (managerBinder == null) {
            Toast.makeText(PcView.this, getResources().getString(R.string.error_manager_not_running), Toast.LENGTH_LONG).show();
            return;
        }
        if (details.state != ComputerDetails.State.ONLINE) {
            Toast.makeText(PcView.this, getResources().getString(R.string.error_pc_offline), Toast.LENGTH_SHORT).show();
            return;
        }
        if (details.runningGameId != 0) {
            ServerHelper.doStart(this, new NvApp("app", details.runningGameId, false), details,
                    managerBinder, true);
        }
        else {
            Toast.makeText(PcView.this, "请选择要串流的应用，连接后将直接进入鼠标模式", Toast.LENGTH_SHORT).show();
            doAppList(details, false, false, true);
        }
    }

    @Override
    public void onOpenAppList(String uuid, boolean showHidden) {
        ComputerDetails details = getComputer(uuid);
        if (details != null) {
            doAppList(details, false, showHidden);
        }
    }

    @Override
    public void onShowDetails(String uuid) {
        ComputerDetails details = getComputer(uuid);
        if (details != null) {
            uiState.setDetailsDialog(new PcDetailsDialog(
                    getResources().getString(R.string.title_details), details.toString()));
        }
    }

    @Override
    public void onTestNetwork() {
        ServerHelper.doNetworkTest(this);
    }

    @Override
    public void onGameStreamEol() {
        HelpLauncher.launchGameStreamEolFaq(this);
    }

    @Override
    public void onRefresh() {
        stopComputerUpdates(true);
        startComputerUpdates();
    }

    private void doPair(final ComputerDetails computer) {
        if (computer.state == ComputerDetails.State.OFFLINE || computer.activeAddress == null) {
            Toast.makeText(PcView.this, getResources().getString(R.string.pair_pc_offline), Toast.LENGTH_SHORT).show();
            return;
        }
        if (managerBinder == null) {
            Toast.makeText(PcView.this, getResources().getString(R.string.error_manager_not_running), Toast.LENGTH_LONG).show();
            return;
        }

        Toast.makeText(PcView.this, getResources().getString(R.string.pairing), Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            @Override
            public void run() {
                NvHTTP httpConn;
                String message;
                boolean success = false;
                try {
                    // Stop updates and wait while pairing
                    stopComputerUpdates(true);

                    httpConn = new NvHTTP(ServerHelper.getCurrentAddressFromComputer(computer),
                            computer.httpsPort, managerBinder.getUniqueId(), computer.serverCert,
                            PlatformBinding.getCryptoProvider(PcView.this));
                    if (httpConn.getPairState() == PairState.PAIRED) {
                        // Don't display any toast, but open the app list
                        message = null;
                        success = true;
                    }
                    else {
                        final String pinStr = PairingManager.generatePinString();

                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                uiState.setPairingPin(pinStr);
                            }
                        });

                        PairingManager pm = httpConn.getPairingManager();

                        PairState pairState = pm.pair(httpConn.getServerInfo(true), pinStr);
                        if (pairState == PairState.PIN_WRONG) {
                            message = getResources().getString(R.string.pair_incorrect_pin);
                        }
                        else if (pairState == PairState.FAILED) {
                            if (computer.runningGameId != 0) {
                                message = getResources().getString(R.string.pair_pc_ingame);
                            }
                            else {
                                message = getResources().getString(R.string.pair_fail);
                            }
                        }
                        else if (pairState == PairState.ALREADY_IN_PROGRESS) {
                            message = getResources().getString(R.string.pair_already_in_progress);
                        }
                        else if (pairState == PairState.PAIRED) {
                            // Just navigate to the app view without displaying a toast
                            message = null;
                            success = true;

                            // Pin this certificate for later HTTPS use
                            managerBinder.getComputer(computer.uuid).serverCert = pm.getPairedCert();

                            // Invalidate reachability information after pairing to force
                            // a refresh before reading pair state again
                            managerBinder.invalidateStateForComputer(computer.uuid);
                        }
                        else {
                            // Should be no other values
                            message = null;
                        }
                    }
                } catch (UnknownHostException e) {
                    message = getResources().getString(R.string.error_unknown_host);
                } catch (FileNotFoundException e) {
                    message = getResources().getString(R.string.error_404);
                } catch (XmlPullParserException | IOException e) {
                    e.printStackTrace();
                    message = e.getMessage();
                }

                final String toastMessage = message;
                final boolean toastSuccess = success;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        uiState.setPairingPin(null);

                        if (toastMessage != null) {
                            Toast.makeText(PcView.this, toastMessage, Toast.LENGTH_LONG).show();
                        }

                        if (toastSuccess) {
                            // Open the app list after a successful pairing attempt
                            doAppList(computer, true, false);
                        }
                        else {
                            // Start polling again if we're still in the foreground
                            startComputerUpdates();
                        }
                    }
                });
            }
        }).start();
    }

    private void doWakeOnLan(final ComputerDetails computer) {
        if (computer.state == ComputerDetails.State.ONLINE) {
            Toast.makeText(PcView.this, getResources().getString(R.string.wol_pc_online), Toast.LENGTH_SHORT).show();
            return;
        }

        if (computer.macAddress == null) {
            Toast.makeText(PcView.this, getResources().getString(R.string.wol_no_mac), Toast.LENGTH_SHORT).show();
            return;
        }

        new Thread(new Runnable() {
            @Override
            public void run() {
                String message;
                try {
                    WakeOnLanSender.sendWolPacket(computer);
                    message = getResources().getString(R.string.wol_waking_msg);
                } catch (IOException e) {
                    message = getResources().getString(R.string.wol_fail);
                }

                final String toastMessage = message;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        Toast.makeText(PcView.this, toastMessage, Toast.LENGTH_LONG).show();
                    }
                });
            }
        }).start();
    }

    private void doUnpair(final ComputerDetails computer) {
        if (computer.state == ComputerDetails.State.OFFLINE || computer.activeAddress == null) {
            Toast.makeText(PcView.this, getResources().getString(R.string.error_pc_offline), Toast.LENGTH_SHORT).show();
            return;
        }
        if (managerBinder == null) {
            Toast.makeText(PcView.this, getResources().getString(R.string.error_manager_not_running), Toast.LENGTH_LONG).show();
            return;
        }

        Toast.makeText(PcView.this, getResources().getString(R.string.unpairing), Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            @Override
            public void run() {
                NvHTTP httpConn;
                String message;
                try {
                    httpConn = new NvHTTP(ServerHelper.getCurrentAddressFromComputer(computer),
                            computer.httpsPort, managerBinder.getUniqueId(), computer.serverCert,
                            PlatformBinding.getCryptoProvider(PcView.this));
                    if (httpConn.getPairState() == PairingManager.PairState.PAIRED) {
                        httpConn.unpair();
                        if (httpConn.getPairState() == PairingManager.PairState.NOT_PAIRED) {
                            message = getResources().getString(R.string.unpair_success);
                        }
                        else {
                            message = getResources().getString(R.string.unpair_fail);
                        }
                    }
                    else {
                        message = getResources().getString(R.string.unpair_error);
                    }
                } catch (UnknownHostException e) {
                    message = getResources().getString(R.string.error_unknown_host);
                } catch (FileNotFoundException e) {
                    message = getResources().getString(R.string.error_404);
                } catch (XmlPullParserException | IOException e) {
                    message = e.getMessage();
                    e.printStackTrace();
                }

                final String toastMessage = message;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        Toast.makeText(PcView.this, toastMessage, Toast.LENGTH_LONG).show();
                    }
                });
            }
        }).start();
    }

    private void doAppList(ComputerDetails computer, boolean newlyPaired, boolean showHiddenGames) {
        doAppList(computer, newlyPaired, showHiddenGames, false);
    }

    private void doAppList(ComputerDetails computer, boolean newlyPaired, boolean showHiddenGames,
                           boolean mouseMode) {
        if (computer.state == ComputerDetails.State.OFFLINE) {
            Toast.makeText(PcView.this, getResources().getString(R.string.error_pc_offline), Toast.LENGTH_SHORT).show();
            return;
        }
        if (managerBinder == null) {
            Toast.makeText(PcView.this, getResources().getString(R.string.error_manager_not_running), Toast.LENGTH_LONG).show();
            return;
        }

        Intent i = new Intent(this, AppView.class);
        i.putExtra(AppView.NAME_EXTRA, computer.name);
        i.putExtra(AppView.UUID_EXTRA, computer.uuid);
        i.putExtra(AppView.NEW_PAIR_EXTRA, newlyPaired);
        i.putExtra(AppView.SHOW_HIDDEN_APPS_EXTRA, showHiddenGames);
        i.putExtra(AppView.MOUSE_MODE_EXTRA, mouseMode);
        startActivity(i);
    }

    private void removeComputer(ComputerDetails details) {
        managerBinder.removeComputer(details);

        new DiskAssetLoader(this).deleteAssetsForComputer(details.uuid);

        // Delete hidden games preference value
        getSharedPreferences(AppView.HIDDEN_APPS_PREF_FILENAME, MODE_PRIVATE)
                .edit()
                .remove(details.uuid)
                .apply();

        // Disable or delete shortcuts referencing this PC
        shortcutHelper.disableComputerShortcut(details,
                getResources().getString(R.string.scut_deleted_pc));

        detailsMap.remove(details.uuid);
        uiState.remove(details.uuid);
    }

    private void updateComputer(ComputerDetails details) {
        detailsMap.put(details.uuid, details);
        uiState.update(details, StreamThumbnailStore.getThumbnailPath(this, details.uuid));
    }

    // 保留旧的网格适配器数据模型，避免影响 PcGridAdapter 的编译
    public static class ComputerObject {
        public ComputerDetails details;

        public ComputerObject(ComputerDetails details) {
            if (details == null) {
                throw new IllegalArgumentException("details must not be null");
            }
            this.details = details;
        }

        @Override
        public String toString() {
            return details.name;
        }
    }
}
