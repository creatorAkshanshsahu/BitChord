package main

import (
	"encoding/json"
	"fmt"
	"io"
	"log"
	"net/http"
	"net/url"
	"os"
	"strings"
	"time"
)

type Manifest struct {
	ID             string    `json:"id"`
	Name           string    `json:"name"`
	Version        string    `json:"version"`
	AllowDownloads bool      `json:"allowDownloads"`
	Resources      []string  `json:"resources"`
	Settings       []Setting `json:"settings,omitempty"`
}

type Setting struct {
	Key     string          `json:"key"`
	Default string          `json:"default"`
	Options []SettingOption `json:"options,omitempty"`
}

type SettingOption struct {
	Value string `json:"value"`
	Label string `json:"label"`
}

type AddonTrack struct {
	ID           string  `json:"id"`
	Title        string  `json:"title"`
	Artist       string  `json:"artist"`
	Album        string  `json:"album,omitempty"`
	Duration     float64 `json:"duration,omitempty"`
	ArtworkURL   string  `json:"artworkURL,omitempty"`
	Format       string  `json:"format,omitempty"`
	AudioQuality string  `json:"audioQuality,omitempty"`
}

type SearchResponse struct {
	Tracks []AddonTrack `json:"tracks"`
}

type StreamResponse struct {
	URL        string `json:"url"`
	Format     string `json:"format"`
	Codec      string `json:"codec"`
	Container  string `json:"container"`
	Manifest   string `json:"manifest"`
	Bitrate    int    `json:"bitrate,omitempty"`
	BitDepth   int    `json:"bitDepth,omitempty"`
	SampleRate int    `json:"sampleRate,omitempty"`
	Quality    string `json:"quality"`
	Encrypted  bool   `json:"encrypted"`
}

var httpClient = &http.Client{Timeout: 12 * time.Second}

func newHandler() http.Handler {
	mux := http.NewServeMux()
	mux.HandleFunc("/manifest.json", handleUnifiedManifest)
	mux.HandleFunc("/search", handleUnifiedSearch)
	mux.HandleFunc("/stream/", handleUnifiedStream)
	mux.HandleFunc("/audius/manifest.json", handleAudiusManifest)
	mux.HandleFunc("/audius/search", handleAudiusSearch)
	mux.HandleFunc("/audius/stream/", handleAudiusStream)
	mux.HandleFunc("/archive/manifest.json", handleArchiveManifest)
	mux.HandleFunc("/archive/search", handleArchiveSearch)
	mux.HandleFunc("/archive/stream/", handleArchiveStream)
	mux.HandleFunc("/health", func(w http.ResponseWriter, _ *http.Request) {
		writeJSON(w, http.StatusOK, map[string]any{"ok": true, "service": "AetherWave Add-on Server", "version": "1.2.0"})
	})
	return withCORS(mux)
}

func withCORS(next http.Handler) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		w.Header().Set("Access-Control-Allow-Origin", "*")
		w.Header().Set("Access-Control-Allow-Headers", "Accept, Content-Type")
		if r.Method == http.MethodOptions {
			w.WriteHeader(http.StatusNoContent)
			return
		}
		next.ServeHTTP(w, r)
	})
}

func writeJSON(w http.ResponseWriter, code int, v any) {
	w.Header().Set("Content-Type", "application/json; charset=utf-8")
	w.WriteHeader(code)
	_ = json.NewEncoder(w).Encode(v)
}

func handleUnifiedManifest(w http.ResponseWriter, _ *http.Request) {
	writeJSON(w, http.StatusOK, Manifest{
		ID:             "com.aetherwave.addon.cloud",
		Name:           "AetherWave Cloud Hi-Res Hub",
		Version:        "1.2.0",
		AllowDownloads: true,
		Resources:      []string{"search", "stream", "settings"},
		Settings: []Setting{
			{
				Key:     "quality",
				Default: "flac",
				Options: []SettingOption{
					{Value: "flac", Label: "Lossless FLAC + 320k"},
					{Value: "320", Label: "High 320 kbps MP3"},
				},
			},
		},
	})
}

func handleAudiusManifest(w http.ResponseWriter, _ *http.Request) {
	writeJSON(w, http.StatusOK, Manifest{
		ID:             "com.aetherwave.addon.audius",
		Name:           "AetherWave Audius 320k",
		Version:        "1.2.0",
		AllowDownloads: true,
		Resources:      []string{"search", "stream"},
	})
}

func handleArchiveManifest(w http.ResponseWriter, _ *http.Request) {
	writeJSON(w, http.StatusOK, Manifest{
		ID:             "com.aetherwave.addon.archive",
		Name:           "AetherWave Archive Lossless",
		Version:        "1.2.0",
		AllowDownloads: true,
		Resources:      []string{"search", "stream", "settings"},
		Settings: []Setting{
			{
				Key:     "quality",
				Default: "flac",
				Options: []SettingOption{
					{Value: "flac", Label: "Lossless FLAC"},
					{Value: "320", Label: "High 320 kbps MP3"},
				},
			},
		},
	})
}

func handleUnifiedSearch(w http.ResponseWriter, r *http.Request) {
	q := strings.TrimSpace(r.URL.Query().Get("q"))
	if q == "" {
		writeJSON(w, http.StatusOK, SearchResponse{Tracks: []AddonTrack{}})
		return
	}
	wantFlac := !strings.EqualFold(r.URL.Query().Get("quality"), "320")
	tracks := make([]AddonTrack, 0, 20)
	if wantFlac {
		if arch, err := searchArchive(q, true); err == nil {
			for _, t := range arch {
				t.ID = "archive:" + t.ID
				tracks = append(tracks, t)
			}
		}
	}
	if aud, err := searchAudius(q); err == nil {
		for _, t := range aud {
			t.ID = "audius:" + t.ID
			tracks = append(tracks, t)
		}
	}
	writeJSON(w, http.StatusOK, SearchResponse{Tracks: tracks})
}

func handleUnifiedStream(w http.ResponseWriter, r *http.Request) {
	id := strings.TrimPrefix(r.URL.Path, "/stream/")
	if strings.HasPrefix(id, "archive:") {
		serveArchiveStream(w, r, strings.TrimPrefix(id, "archive:"))
		return
	}
	serveAudiusStream(w, strings.TrimPrefix(id, "audius:"))
}

func handleAudiusSearch(w http.ResponseWriter, r *http.Request) {
	q := strings.TrimSpace(r.URL.Query().Get("q"))
	if q == "" {
		writeJSON(w, http.StatusOK, SearchResponse{Tracks: []AddonTrack{}})
		return
	}
	tracks, err := searchAudius(q)
	if err != nil {
		writeJSON(w, http.StatusBadGateway, map[string]string{"error": err.Error()})
		return
	}
	writeJSON(w, http.StatusOK, SearchResponse{Tracks: tracks})
}

func handleAudiusStream(w http.ResponseWriter, r *http.Request) {
	id := strings.TrimPrefix(r.URL.Path, "/audius/stream/")
	serveAudiusStream(w, id)
}

func serveAudiusStream(w http.ResponseWriter, id string) {
	id = strings.TrimSpace(id)
	if id == "" {
		writeJSON(w, http.StatusNotFound, map[string]string{"error": "missing track id"})
		return
	}
	streamURL := fmt.Sprintf("https://api.audius.co/v1/tracks/%s/stream?app_name=AetherWave", url.PathEscape(id))
	writeJSON(w, http.StatusOK, StreamResponse{
		URL:        streamURL,
		Format:     "mp3",
		Codec:      "mp3",
		Container:  "mp3",
		Manifest:   "none",
		Bitrate:    320,
		SampleRate: 44100,
		Quality:    "Audius · 320 kbps MP3",
		Encrypted:  false,
	})
}

func handleArchiveSearch(w http.ResponseWriter, r *http.Request) {
	q := strings.TrimSpace(r.URL.Query().Get("q"))
	if q == "" {
		writeJSON(w, http.StatusOK, SearchResponse{Tracks: []AddonTrack{}})
		return
	}
	wantFlac := !strings.EqualFold(r.URL.Query().Get("quality"), "320")
	tracks, err := searchArchive(q, wantFlac)
	if err != nil {
		writeJSON(w, http.StatusBadGateway, map[string]string{"error": err.Error()})
		return
	}
	writeJSON(w, http.StatusOK, SearchResponse{Tracks: tracks})
}

func handleArchiveStream(w http.ResponseWriter, r *http.Request) {
	id := strings.TrimPrefix(r.URL.Path, "/archive/stream/")
	serveArchiveStream(w, r, id)
}

func serveArchiveStream(w http.ResponseWriter, r *http.Request, itemID string) {
	itemID = strings.TrimSpace(itemID)
	if itemID == "" {
		writeJSON(w, http.StatusNotFound, map[string]string{"error": "missing archive item id"})
		return
	}
	wantFlac := !strings.EqualFold(r.URL.Query().Get("quality"), "320")
	body, err := getBytes("https://archive.org/metadata/" + url.PathEscape(itemID))
	if err != nil {
		writeJSON(w, http.StatusBadGateway, map[string]string{"error": err.Error()})
		return
	}
	var meta struct {
		Files []struct {
			Name   string `json:"name"`
			Format string `json:"format"`
		} `json:"files"`
	}
	if err := json.Unmarshal(body, &meta); err != nil {
		writeJSON(w, http.StatusBadGateway, map[string]string{"error": "invalid metadata"})
		return
	}
	var flacName, mp3Name string
	for _, f := range meta.Files {
		lower := strings.ToLower(f.Name)
		fmtLower := strings.ToLower(f.Format)
		if flacName == "" && (strings.HasSuffix(lower, ".flac") || strings.Contains(fmtLower, "flac")) {
			flacName = f.Name
		}
		if mp3Name == "" && (strings.HasSuffix(lower, ".mp3") || strings.Contains(fmtLower, "mp3")) {
			mp3Name = f.Name
		}
	}
	chosen := flacName
	if !wantFlac || chosen == "" {
		if mp3Name != "" {
			chosen = mp3Name
		}
	}
	if chosen == "" {
		writeJSON(w, http.StatusNotFound, map[string]string{"error": "no playable audio found"})
		return
	}
	parts := strings.Split(chosen, "/")
	for i, p := range parts {
		parts[i] = url.PathEscape(p)
	}
	streamURL := fmt.Sprintf("https://archive.org/download/%s/%s", url.PathEscape(itemID), strings.Join(parts, "/"))
	isFlac := strings.HasSuffix(strings.ToLower(chosen), ".flac")
	if isFlac {
		writeJSON(w, http.StatusOK, StreamResponse{
			URL:        streamURL,
			Format:     "flac",
			Codec:      "flac",
			Container:  "flac",
			Manifest:   "none",
			BitDepth:   16,
			SampleRate: 44100,
			Quality:    "Archive · Lossless FLAC · 16-bit · 44.1 kHz",
			Encrypted:  false,
		})
	} else {
		writeJSON(w, http.StatusOK, StreamResponse{
			URL:        streamURL,
			Format:     "mp3",
			Codec:      "mp3",
			Container:  "mp3",
			Manifest:   "none",
			Bitrate:    320,
			SampleRate: 44100,
			Quality:    "Archive · 320 kbps MP3",
			Encrypted:  false,
		})
	}
}

func searchAudius(q string) ([]AddonTrack, error) {
	u := "https://api.audius.co/v1/tracks/search?app_name=AetherWave&query=" + url.QueryEscape(q)
	body, err := getBytes(u)
	if err != nil {
		return nil, err
	}
	var resp struct {
		Data []struct {
			ID       string  `json:"id"`
			Title    string  `json:"title"`
			Duration float64 `json:"duration"`
			Artwork  map[string]string `json:"artwork"`
			User     struct {
				Name string `json:"name"`
			} `json:"user"`
		} `json:"data"`
	}
	if err := json.Unmarshal(body, &resp); err != nil {
		return nil, err
	}
	out := make([]AddonTrack, 0, len(resp.Data))
	for i, item := range resp.Data {
		if i >= 12 || item.ID == "" || item.Title == "" {
			continue
		}
		art := item.Artwork["480x480"]
		if art == "" {
			art = item.Artwork["150x150"]
		}
		out = append(out, AddonTrack{
			ID:           item.ID,
			Title:        item.Title,
			Artist:       item.User.Name,
			Duration:     item.Duration,
			ArtworkURL:   art,
			Format:       "mp3",
			AudioQuality: "320 kbps",
		})
	}
	return out, nil
}

func searchArchive(q string, wantFlac bool) ([]AddonTrack, error) {
	formatFilter := `"VBR MP3"`
	if wantFlac {
		formatFilter = "Flac"
	}
	lucene := fmt.Sprintf("mediatype:(audio) AND format:(%s) AND (%s)", formatFilter, q)
	u := "https://archive.org/advancedsearch.php?q=" + url.QueryEscape(lucene) +
		"&fl[]=identifier&fl[]=title&fl[]=creator&rows=10&page=1&output=json"
	body, err := getBytes(u)
	if err != nil {
		return nil, err
	}
	var resp struct {
		Response struct {
			Docs []struct {
				Identifier string `json:"identifier"`
				Title      string `json:"title"`
				Creator    any    `json:"creator"`
			} `json:"docs"`
		} `json:"response"`
	}
	if err := json.Unmarshal(body, &resp); err != nil {
		return nil, err
	}
	out := make([]AddonTrack, 0, len(resp.Response.Docs))
	for _, d := range resp.Response.Docs {
		if d.Identifier == "" || d.Title == "" {
			continue
		}
		artist := "Internet Archive"
		switch v := d.Creator.(type) {
		case string:
			if v != "" {
				artist = v
			}
		case []any:
			if len(v) > 0 {
				if s, ok := v[0].(string); ok && s != "" {
					artist = s
				}
			}
		}
		fmtLabel := "mp3"
		qualLabel := "320 kbps"
		if wantFlac {
			fmtLabel = "flac"
			qualLabel = "LOSSLESS FLAC"
		}
		out = append(out, AddonTrack{
			ID:           d.Identifier,
			Title:        d.Title,
			Artist:       artist,
			ArtworkURL:   "https://archive.org/services/img/" + d.Identifier,
			Format:       fmtLabel,
			AudioQuality: qualLabel,
		})
	}
	return out, nil
}

func getBytes(u string) ([]byte, error) {
	req, err := http.NewRequest(http.MethodGet, u, nil)
	if err != nil {
		return nil, err
	}
	req.Header.Set("Accept", "application/json")
	req.Header.Set("User-Agent", "AetherWave-AddonServer/1.2.0")
	resp, err := httpClient.Do(req)
	if err != nil {
		return nil, err
	}
	defer resp.Body.Close()
	if resp.StatusCode < 200 || resp.StatusCode >= 300 {
		return nil, fmt.Errorf("upstream HTTP %d", resp.StatusCode)
	}
	return io.ReadAll(io.LimitReader(resp.Body, 4*1024*1024))
}

func main() {
	port := os.Getenv("PORT")
	if port == "" {
		port = "8787"
	}
	addr := ":" + port
	log.Printf("AetherWave Add-on Source Server listening on %s", addr)
	log.Fatal(http.ListenAndServe(addr, newHandler()))
}
