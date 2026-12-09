import { createSlice, createAsyncThunk } from '@reduxjs/toolkit'
import { AuthState, User } from '../../types'
import { authApi } from '../../services/api'

const initialState: AuthState = {
  user: null,
  token: localStorage.getItem('token'),
  isAuthenticated: false,
  authInitialized: false,
  loading: false,
  error: null,
}

export const login = createAsyncThunk(
  'auth/login',
  async (
    { email, password }: { email: string; password: string },
    { rejectWithValue }
  ) => {
    try {
      const response = await authApi.login({ email, password })
      const { token, user } = response.data
      return { token, user }
    } catch (error: any) {
      return rejectWithValue(
        error?.message || 'Login failed. Please check your credentials and try again.'
      )
    }
  }
)

export const register = createAsyncThunk(
  'auth/register',
  async (
    userData: {
      firstName: string
      lastName: string
      email: string
      password: string
    },
    { rejectWithValue }
  ) => {
    try {
      const response = await authApi.register(userData)
      return response.data
    } catch (error: any) {
      return rejectWithValue(error?.message || 'Registration failed. Please try again.')
    }
  }
)

export const getProfile = createAsyncThunk(
  'auth/getProfile',
  async (_, { rejectWithValue }) => {
    try {
      const response = await authApi.getProfile()
      return response.data
    } catch (error: any) {
      return rejectWithValue({
        message: error?.message || 'Unable to restore your session.',
        status: error?.response?.status,
      })
    }
  }
)

export const updateProfile = createAsyncThunk(
  'auth/updateProfile',
  async (userData: Partial<User>) => {
    const response = await authApi.updateProfile(userData)
    return response.data
  }
)

const authSlice = createSlice({
  name: 'auth',
  initialState,
  reducers: {
    logout: (state) => {
      state.user = null
      state.token = null
      state.isAuthenticated = false
      state.authInitialized = true
      localStorage.removeItem('token')
    },
    markAuthInitialized: (state) => {
      state.authInitialized = true
    },
    clearError: (state) => {
      state.error = null
    },
  },
  extraReducers: (builder) => {
    builder
      // Login
      .addCase(login.pending, (state) => {
        state.loading = true
        state.error = null
      })
      .addCase(login.fulfilled, (state, action) => {
        state.loading = false
        state.isAuthenticated = true
        state.authInitialized = true
        state.user = action.payload.user
        state.token = action.payload.token
        state.error = null
        
        localStorage.setItem('token', action.payload.token)

      })
      .addCase(login.rejected, (state, action) => {
        state.loading = false
        state.error = action.payload as string
        state.authInitialized = true
        state.isAuthenticated = false
        state.user = null
        state.token = null
        localStorage.removeItem('token')
      })
      // Register
      .addCase(register.pending, (state) => {
        state.loading = true
        state.error = null
      })
      .addCase(register.fulfilled, (state) => {
        state.loading = false
      })
      .addCase(register.rejected, (state, action) => {
        state.loading = false
        state.error = (action.payload as string) || action.error.message || 'Registration failed'
      })
      // Get Profile
      .addCase(getProfile.pending, (state) => {
        state.loading = true
        state.error = null
      })
      .addCase(getProfile.fulfilled, (state, action) => {
        state.loading = false
        state.user = action.payload
        state.isAuthenticated = true
        state.authInitialized = true
      })
      .addCase(getProfile.rejected, (state, action) => {
        state.loading = false
        state.user = null
        state.isAuthenticated = false
        state.authInitialized = true

        const failure = action.payload as { message?: string; status?: number } | undefined
        state.error = failure?.message || action.error.message || 'Failed to restore session'

        if (failure?.status === 401 || failure?.status === 403) {
          state.token = null
          localStorage.removeItem('token')
        }
      })
      // Update Profile
      .addCase(updateProfile.pending, (state) => {
        state.loading = true
        state.error = null
      })
      .addCase(updateProfile.fulfilled, (state, action) => {
        state.loading = false
        state.user = action.payload
      })
      .addCase(updateProfile.rejected, (state, action) => {
        state.loading = false
        state.error = action.error.message || 'Failed to update profile'
      })
  },
})

export const { logout, clearError, markAuthInitialized } = authSlice.actions
export default authSlice.reducer 