package main

import (
	_ "embed"
	"flag"
	"fmt"
	"log"
	"net"
	"net/http"
	"os"
	"os/signal"
	"syscall"

	"gimmewifi/internal/autostart"
	"gimmewifi/internal/engine"
	"gimmewifi/internal/launcher"
	"gimmewifi/internal/portal"
	"gimmewifi/internal/server"
	"gimmewifi/internal/storage"
)

//go:embed ui/index.html
var uiHTML []byte

func main() {
	background := flag.Bool("background", false, "Run silently in background without opening window")
	flag.Parse()

	configDir, err := storage.DefaultConfigDir()
	if err != nil {
		log.Fatal(err)
	}
	store, err := storage.NewStore(configDir)
	if err != nil {
		log.Fatal(err)
	}

	snap := store.Snapshot()
	_ = autostart.SetEnabled(snap.Settings.StartOnBoot)

	client := portal.NewClient()
	manager := engine.NewManager(store, client)
	stopCh := make(chan struct{})
	manager.StartBackgroundLoop(stopCh)

	ln, err := net.Listen("tcp", "127.0.0.1:47821")
	if err != nil {
		// If already running in background, just open the existing UI window and exit
		if !*background {
			launcher.OpenAppWindow("http://127.0.0.1:47821")
		}
		return
	}

	srv := server.New(store, manager, uiHTML)
	httpServer := &http.Server{Handler: srv.Handler()}
	go func() {
		if err := httpServer.Serve(ln); err != nil && err != http.ErrServerClosed {
			log.Println(err)
		}
	}()

	url := fmt.Sprintf("http://%s", ln.Addr().String())
	if !*background {
		launcher.OpenAppWindow(url)
	}

	sigCh := make(chan os.Signal, 1)
	signal.Notify(sigCh, os.Interrupt, syscall.SIGTERM)
	<-sigCh
	close(stopCh)
	_ = httpServer.Close()
}
