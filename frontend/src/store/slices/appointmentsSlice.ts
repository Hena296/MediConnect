
import { createSlice, createAsyncThunk } from "@reduxjs/toolkit";
import { Appointment } from "../../types";
import { appointmentApi } from "../../services/api";

interface AppointmentsState {
  appointments: Appointment[];
  currentAppointment: Appointment | null;
  loading: boolean;
  error: string | null;
}

const initialState: AppointmentsState = {
  appointments: [],
  currentAppointment: null,
  loading: false,
  error: null,
};

export const fetchAppointments = createAsyncThunk(
  "appointments/fetchAll",
  async () => {
    const response = await appointmentApi.getAll();
    return response.data;
  }
);

export const fetchAppointmentById = createAsyncThunk(
  "appointments/fetchById",
  async (id: number) => {
    const response = await appointmentApi.getById(id);
    return response.data;
  }
);

export const fetchAppointmentsByDateRange = createAsyncThunk(
  "appointments/fetchByDateRange",
  async ({ start, end }: { start: string; end: string }) => {
    const response = await appointmentApi.getByDateRange(start, end);
    return response.data;
  }
);

export const createAppointment = createAsyncThunk(
  "appointments/create",
  async (
    appointmentData: Omit<Appointment, "id" | "createdAt" | "updatedAt">,
    { rejectWithValue }
  ) => {
    try {
      if (!appointmentData.title) {
        return rejectWithValue("Title is required");
      }

      if (!appointmentData.appointmentDateTime) {
        return rejectWithValue("Appointment date and time are required");
      }

      if (!appointmentData.doctor) {
        return rejectWithValue("Doctor selection is required");
      }

      const response = await appointmentApi.create(appointmentData);
      return response.data;
    } catch (error: any) {
      const message =
        error?.response?.data?.error ||
        error?.response?.data?.message ||
        error?.message ||
        (typeof error === "string"
          ? error
          : "Failed to create appointment");

      return rejectWithValue(message);
    }
  }
);

export const updateAppointment = createAsyncThunk(
  "appointments/update",
  async ({
    id,
    appointmentData,
  }: {
    id: number;
    appointmentData: Partial<Appointment>;
  }) => {
    const response = await appointmentApi.update(id, appointmentData);
    return response.data;
  }
);

export const deleteAppointment = createAsyncThunk(
  "appointments/delete",
  async (id: number) => {
    await appointmentApi.delete(id);
    return id;
  }
);

export const fetchMyAppointments = createAsyncThunk(
  "appointments/fetchMyAppointments",
  async () => {
    const response = await appointmentApi.getMyAppointments();
    return response.data;
  }
);

export const fetchMyUpcomingAppointments = createAsyncThunk(
  "appointments/fetchMyUpcomingAppointments",
  async () => {
    const response = await appointmentApi.getMyUpcomingAppointments();
    return response.data;
  }
);

export const confirmAppointment = createAsyncThunk(
  "appointments/confirm",
  async (id: number) => {
    const response = await appointmentApi.confirmAppointment(id);
    return response.data;
  }
);

const appointmentsSlice = createSlice({
  name: "appointments",
  initialState,
  reducers: {
    clearCurrentAppointment: (state) => {
      state.currentAppointment = null;
    },
    clearAppointmentsError: (state) => {
      state.error = null;
    },
    setAppointments: (state, action) => {
      state.appointments = action.payload;
      state.loading = false;
      state.error = null;
    },
  },
  extraReducers: (builder) => {
    builder
      .addCase(fetchAppointments.pending, (state) => {
        state.loading = true;
        state.error = null;
      })
      .addCase(fetchAppointments.fulfilled, (state, action) => {
        state.loading = false;
        state.appointments = action.payload;
      })
      .addCase(fetchAppointments.rejected, (state, action) => {
        state.loading = false;
        state.error = action.error.message || "Failed to fetch appointments";
      })

      .addCase(fetchAppointmentById.pending, (state) => {
        state.loading = true;
        state.error = null;
      })
      .addCase(fetchAppointmentById.fulfilled, (state, action) => {
        state.loading = false;
        state.currentAppointment = action.payload;
      })
      .addCase(fetchAppointmentById.rejected, (state, action) => {
        state.loading = false;
        state.error = action.error.message || "Failed to fetch appointment";
      })

      .addCase(fetchAppointmentsByDateRange.pending, (state) => {
        state.loading = true;
        state.error = null;
      })
      .addCase(fetchAppointmentsByDateRange.fulfilled, (state, action) => {
        state.loading = false;
        state.appointments = action.payload;
      })
      .addCase(fetchAppointmentsByDateRange.rejected, (state, action) => {
        state.loading = false;
        state.error =
          action.error.message ||
          "Failed to fetch appointments by date range";
      })

      .addCase(createAppointment.pending, (state) => {
        state.loading = true;
        state.error = null;
      })
      .addCase(createAppointment.fulfilled, (state, action) => {
        state.loading = false;
        state.appointments.push(action.payload);
        state.currentAppointment = action.payload;
      })
      .addCase(createAppointment.rejected, (state, action) => {
        state.loading = false;
        state.error =
          (action.payload as string) ||
          action.error.message ||
          "Failed to create appointment";
      })

      .addCase(updateAppointment.pending, (state) => {
        state.loading = true;
        state.error = null;
      })
      .addCase(updateAppointment.fulfilled, (state, action) => {
        state.loading = false;

        const index = state.appointments.findIndex(
          (appointment) => appointment.id === action.payload.id
        );

        if (index !== -1) {
          state.appointments[index] = action.payload;
        }

        state.currentAppointment = action.payload;
      })
      .addCase(updateAppointment.rejected, (state, action) => {
        state.loading = false;
        state.error = action.error.message || "Failed to update appointment";
      })

      .addCase(deleteAppointment.pending, (state) => {
        state.loading = true;
        state.error = null;
      })
      .addCase(deleteAppointment.fulfilled, (state, action) => {
        state.loading = false;

        state.appointments = state.appointments.filter(
          (appointment) => appointment.id !== action.payload
        );

        if (state.currentAppointment?.id === action.payload) {
          state.currentAppointment = null;
        }
      })
      .addCase(deleteAppointment.rejected, (state, action) => {
        state.loading = false;
        state.error = action.error.message || "Failed to delete appointment";
      })

      .addCase(fetchMyAppointments.pending, (state) => {
        state.loading = true;
        state.error = null;
      })
      .addCase(fetchMyAppointments.fulfilled, (state, action) => {
        state.loading = false;
        state.appointments = action.payload;
      })
      .addCase(fetchMyAppointments.rejected, (state, action) => {
        state.loading = false;
        state.error =
          action.error.message || "Failed to fetch your appointments";
      })

      .addCase(fetchMyUpcomingAppointments.pending, (state) => {
        state.loading = true;
        state.error = null;
      })
      .addCase(fetchMyUpcomingAppointments.fulfilled, (state, action) => {
        state.loading = false;
        state.appointments = action.payload;
      })
      .addCase(fetchMyUpcomingAppointments.rejected, (state, action) => {
        state.loading = false;
        state.error =
          action.error.message ||
          "Failed to fetch your upcoming appointments";
      })

      .addCase(confirmAppointment.pending, (state) => {
        state.loading = true;
        state.error = null;
      })
      .addCase(confirmAppointment.fulfilled, (state, action) => {
        state.loading = false;

        const index = state.appointments.findIndex(
          (appointment) => appointment.id === action.payload.id
        );

        if (index !== -1) {
          state.appointments[index] = action.payload;
        }

        if (state.currentAppointment?.id === action.payload.id) {
          state.currentAppointment = action.payload;
        }
      })
      .addCase(confirmAppointment.rejected, (state, action) => {
        state.loading = false;
        state.error =
          action.error.message || "Failed to confirm appointment";
      });
  },
});

export const {
  clearCurrentAppointment,
  clearAppointmentsError,
  setAppointments,
} = appointmentsSlice.actions;

export default appointmentsSlice.reducer;
