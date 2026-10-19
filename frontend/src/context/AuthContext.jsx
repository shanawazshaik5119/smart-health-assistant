import React, { createContext, useContext, useState, useEffect } from 'react';
import { authService } from '../services/api';

const AuthContext = createContext(null);

export const AuthProvider = ({ children }) => {
  const [user, setUser] = useState(() => {
    const savedUser = localStorage.getItem('docusphere_user');
    return savedUser ? JSON.parse(savedUser) : null;
  });
  const [token, setToken] = useState(() => localStorage.getItem('docusphere_token') || null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    const verifyAuth = async () => {
      const savedToken = localStorage.getItem('docusphere_token');
      if (savedToken) {
        try {
          const userData = await authService.getMe();
          setUser(userData);
          localStorage.setItem('docusphere_user', JSON.stringify(userData));
        } catch (error) {
          console.warn('Session expired or invalid token', error);
          logout();
        }
      }
      setLoading(false);
    };

    verifyAuth();
  }, []);

  const login = async (username, password) => {
    const data = await authService.login({ username, password });
    const userProfile = {
      id: data.id,
      username: data.username,
      email: data.email,
      fullName: data.fullName,
      role: data.role,
    };

    setToken(data.token);
    setUser(userProfile);
    localStorage.setItem('docusphere_token', data.token);
    localStorage.setItem('docusphere_user', JSON.stringify(userProfile));
    return data;
  };

  const register = async (userData) => {
    const data = await authService.register(userData);
    const userProfile = {
      id: data.id,
      username: data.username,
      email: data.email,
      fullName: data.fullName,
      role: data.role,
    };

    setToken(data.token);
    setUser(userProfile);
    localStorage.setItem('docusphere_token', data.token);
    localStorage.setItem('docusphere_user', JSON.stringify(userProfile));
    return data;
  };

  const logout = () => {
    setToken(null);
    setUser(null);
    localStorage.removeItem('docusphere_token');
    localStorage.removeItem('docusphere_user');
  };

  return (
    <AuthContext.Provider value={{ user, token, isAuthenticated: !!token, loading, login, register, logout }}>
      {children}
    </AuthContext.Provider>
  );
};

export const useAuth = () => {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error('useAuth must be used within an AuthProvider');
  }
  return context;
};
