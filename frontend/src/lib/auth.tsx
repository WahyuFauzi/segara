import {
  createContext,
  createSignal,
  onCleanup,
  onMount,
  useContext,
  type Accessor,
  type JSX,
} from "solid-js";
import { useNavigate } from "@solidjs/router";
import { api, readToken, setUnauthorizedHandler, writeToken } from "./api";
import type { LoginResponse, User } from "./types";

interface AuthContextValue {
  user: Accessor<User | null>;
  token: Accessor<string | null>;
  loading: Accessor<boolean>;
  login: (username: string, password: string) => Promise<User>;
  logout: () => void;
}

const AuthContext = createContext<AuthContextValue>();

export function AuthProvider(props: { children: JSX.Element }) {
  const navigate = useNavigate();
  const initialToken = readToken();
  const [user, setUser] = createSignal<User | null>(null);
  const [token, setToken] = createSignal<string | null>(initialToken);
  const [loading, setLoading] = createSignal(initialToken !== null);

  const clearSession = () => {
    writeToken(null);
    setToken(null);
    setUser(null);
  };

  onMount(() => {
    setUnauthorizedHandler(clearSession);

    if (initialToken === null) {
      setLoading(false);
      return;
    }

    // A token survived a reload: validate it against /me before trusting it.
    void (async () => {
      try {
        setUser(await api<User>("/v1/auth/me"));
      } catch {
        clearSession();
      } finally {
        setLoading(false);
      }
    })();
  });

  onCleanup(() => setUnauthorizedHandler(null));

  const login = async (username: string, password: string): Promise<User> => {
    const result = await api<LoginResponse>("/v1/auth/login", {
      method: "POST",
      body: { username, password },
      auth: false,
    });

    writeToken(result.token);
    setToken(result.token);

    // Confirm the principal (tenant, user, role) that the token actually carries.
    const me = await api<User>("/v1/auth/me");
    setUser(me);
    return me;
  };

  const logout = () => {
    clearSession();
    navigate("/login", { replace: true });
  };

  return (
    <AuthContext.Provider value={{ user, token, loading, login, logout }}>
      {props.children}
    </AuthContext.Provider>
  );
}

export function useAuth(): AuthContextValue {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error("useAuth must be used inside an AuthProvider");
  }
  return context;
}
