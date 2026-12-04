package portal

import (
	"crypto/tls"
	"fmt"
	"io"
	"net"
	"net/http"
	"net/url"
	"strings"
	"time"
)

type ConnectivityStatus int

const (
	StatusOffline ConnectivityStatus = iota
	StatusCaptivePortal
	StatusOnline
)

type LoginOutcome struct {
	Success            bool
	InvalidCredentials bool
	Message            string
}

type Client struct {
	portalClient *http.Client
	probeClient  *http.Client
}

func NewClient() *Client {
	// Sophos captive portal at rr.pes.edu:8090 uses an internal/self-signed campus cert.
	// Scoped exclusively to portalClient.
	portalTransport := &http.Transport{
		TLSClientConfig: &tls.Config{
			InsecureSkipVerify: true, //nolint:gosec // Scoped to campus captive portal host
		},
		DialContext: (&net.Dialer{Timeout: 6 * time.Second}).DialContext,
	}
	probeTransport := &http.Transport{
		DialContext: (&net.Dialer{Timeout: 5 * time.Second}).DialContext,
	}

	return &Client{
		portalClient: &http.Client{
			Timeout:   12 * time.Second,
			Transport: portalTransport,
		},
		probeClient: &http.Client{
			Timeout:   5 * time.Second,
			Transport: probeTransport,
			CheckRedirect: func(req *http.Request, via []*http.Request) error {
				return http.ErrUseLastResponse
			},
		},
	}
}

func (c *Client) CheckConnectivity(probeURL string) (ConnectivityStatus, string) {
	if probeURL == "" {
		probeURL = "http://connectivitycheck.gstatic.com/generate_204"
	}
	resp, err := c.probeClient.Get(probeURL)
	if err != nil {
		// If HTTPS probe fails due to captive portal cert interception, check HTTP probe too
		if strings.HasPrefix(probeURL, "https://") {
			return c.CheckConnectivity("http://connectivitycheck.gstatic.com/generate_204")
		}
		return StatusOffline, err.Error()
	}
	defer resp.Body.Close()

	switch resp.StatusCode {
	case http.StatusNoContent:
		return StatusOnline, "Connected to Internet"
	case http.StatusMovedPermanently, http.StatusFound, http.StatusSeeOther,
		http.StatusTemporaryRedirect, http.StatusPermanentRedirect, 511:
		return StatusCaptivePortal, resp.Header.Get("Location")
	case http.StatusOK:
		return StatusCaptivePortal, "Captive portal intercepted connection"
	default:
		return StatusOffline, fmt.Sprintf("Unexpected probe status %d", resp.StatusCode)
	}
}

func (c *Client) LoginSophos(portalURL, username, password string) LoginOutcome {
	base, err := url.Parse(strings.TrimSpace(portalURL))
	if err != nil || base.Host == "" {
		return LoginOutcome{Message: "Invalid portal URL"}
	}
	loginEndpoint := fmt.Sprintf("%s://%s/login.xml", base.Scheme, base.Host)
	form := url.Values{}
	form.Set("mode", "191")
	form.Set("username", username)
	form.Set("password", password)
	form.Set("a", fmt.Sprintf("%d", time.Now().UnixMilli()))
	form.Set("producttype", "0")

	req, err := http.NewRequest(http.MethodPost, loginEndpoint, strings.NewReader(form.Encode()))
	if err != nil {
		return LoginOutcome{Message: err.Error()}
	}
	req.Header.Set("Content-Type", "application/x-www-form-urlencoded")

	resp, err := c.portalClient.Do(req)
	if err != nil {
		return LoginOutcome{Message: err.Error()}
	}
	defer resp.Body.Close()
	rawBody, _ := io.ReadAll(io.LimitReader(resp.Body, 32*1024))
	return ParseSophosResponse(string(rawBody), resp.StatusCode)
}

func (c *Client) LogoutSophos(portalURL, username string) error {
	base, err := url.Parse(strings.TrimSpace(portalURL))
	if err != nil || base.Host == "" {
		return fmt.Errorf("invalid portal URL")
	}
	logoutEndpoint := fmt.Sprintf("%s://%s/logout.xml", base.Scheme, base.Host)
	form := url.Values{}
	form.Set("mode", "193")
	form.Set("username", username)
	form.Set("a", fmt.Sprintf("%d", time.Now().UnixMilli()))
	form.Set("producttype", "0")

	req, err := http.NewRequest(http.MethodPost, logoutEndpoint, strings.NewReader(form.Encode()))
	if err != nil {
		return err
	}
	req.Header.Set("Content-Type", "application/x-www-form-urlencoded")
	resp, err := c.portalClient.Do(req)
	if err != nil {
		return err
	}
	resp.Body.Close()
	return nil
}

func ParseSophosResponse(body string, statusCode int) LoginOutcome {
	lower := strings.ToLower(body)
	invalidPatterns := []string{
		"invalid user name",
		"invalid username",
		"invalid password",
		"wrong password",
		"maximum login limit",
		"could not log you on",
		"authentication rejected",
	}
	for _, p := range invalidPatterns {
		if strings.Contains(lower, p) {
			return LoginOutcome{
				Success:            false,
				InvalidCredentials: true,
				Message:            fmt.Sprintf("Portal rejected credentials (%s)", p),
			}
		}
	}

	successPatterns := []string{
		"signed in",
		"successfully logged in",
		"login successful",
		"<status><![cdata[live]]></status>",
		"<status>live</status>",
	}
	for _, p := range successPatterns {
		if strings.Contains(lower, p) {
			return LoginOutcome{
				Success: true,
				Message: "Signed in",
			}
		}
	}

	if statusCode >= 400 {
		return LoginOutcome{Message: fmt.Sprintf("Portal returned HTTP %d", statusCode)}
	}
	return LoginOutcome{Message: "Unrecognized portal response"}
}
