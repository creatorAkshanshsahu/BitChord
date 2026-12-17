package main

import (
	"encoding/json"
	"net/http"
	"net/http/httptest"
	"testing"
)

func TestManifestAndStreamEndpoints(t *testing.T) {
	srv := httptest.NewServer(newHandler())
	defer srv.Close()

	for _, path := range []string{"/manifest.json", "/audius/manifest.json", "/archive/manifest.json"} {
		resp, err := http.Get(srv.URL + path)
		if err != nil {
			t.Fatalf("GET %s failed: %v", path, err)
		}
		defer resp.Body.Close()
		if resp.StatusCode != http.StatusOK {
			t.Fatalf("GET %s status=%d", path, resp.StatusCode)
		}
		var m Manifest
		if err := json.NewDecoder(resp.Body).Decode(&m); err != nil {
			t.Fatalf("decode %s: %v", path, err)
		}
		if m.ID == "" || len(m.Resources) < 2 {
			t.Fatalf("invalid manifest %+v", m)
		}
	}

	// Audius stream resolution returns compliant StreamResponse JSON
	sResp, err := http.Get(srv.URL + "/audius/stream/track123")
	if err != nil {
		t.Fatalf("audius stream failed: %v", err)
	}
	defer sResp.Body.Close()
	if sResp.StatusCode != http.StatusOK {
		t.Fatalf("audius stream status=%d", sResp.StatusCode)
	}
	var st StreamResponse
	if err := json.NewDecoder(sResp.Body).Decode(&st); err != nil {
		t.Fatalf("decode stream: %v", err)
	}
	if st.URL == "" || st.Codec != "mp3" || st.Bitrate != 320 {
		t.Fatalf("unexpected stream payload: %+v", st)
	}
}
