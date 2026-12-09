
import { useCallback } from "react";
import { useDispatch, useSelector } from "react-redux";
import { AppDispatch, RootState } from "../store";
import { appointmentApi } from "../services/api";
import {
  fetchAppointments,
  fetchAppointmentById,
  fetchAppointmentsByDateRange,
  createAppointment,
  updateAppointment,
  deleteAppointment,
  fetchMyAppointments,
  fetchMyUpcomingAppointments,
  clearCurrentAppointment,
  clearAppointmentsError,
} from "../store/slices/appointmentsSlice";
import { Appointment } from "../types";

export const useAppointments = () => {
  const dispatch = useDispatch<AppDispatch>();

  const { appointments, currentAppointment, loading, error } = useSelector(
    (state: RootState) => state.appointments
  );

  const { user } = useSelector((state: RootState) => state.auth);

  const getAppointments = useCallback(() => {
    if (user?.role === "ROLE_ADMIN") {
      return dispatch(fetchAppointments());
    }

    return dispatch(fetchMyAppointments());
  }, [dispatch, user?.role]);

  const getAppointmentById = useCallback(
    (id: number) => {
      return dispatch(fetchAppointmentById(id));
    },
    [dispatch]
  );

  const getAppointmentsByDateRange = useCallback(
    (start: string, end: string) => {
      if (start && end) {
        return dispatch(fetchAppointmentsByDateRange({ start, end }));
      }

      return Promise.resolve();
    },
    [dispatch]
  );

  const addAppointment = useCallback(
    (
      appointmentData: Omit<
        Appointment,
        "id" | "createdAt" | "updatedAt"
      >
    ) => {
      return dispatch(createAppointment(appointmentData));
    },
    [dispatch]
  );

  const editAppointment = useCallback(
    (id: number, appointmentData: Partial<Appointment>) => {
      return dispatch(updateAppointment({ id, appointmentData }));
    },
    [dispatch]
  );

  const removeAppointment = useCallback(
    (id: number) => {
      return dispatch(deleteAppointment(id));
    },
    [dispatch]
  );

  const rejectAppointment = useCallback(
    async (id: number, reason: string) => {
      const response = await appointmentApi.rejectAppointment(id, reason);

      if (user?.role === "ROLE_ADMIN") {
        await dispatch(fetchAppointments());
      } else {
        await dispatch(fetchMyAppointments());
      }
      await dispatch(fetchMyUpcomingAppointments());

      return response.data;
    },
    [dispatch, user?.role]
  );

  const getMyAppointments = useCallback(() => {
    return dispatch(fetchMyAppointments());
  }, [dispatch]);

  const getMyUpcomingAppointments = useCallback(() => {
    return dispatch(fetchMyUpcomingAppointments());
  }, [dispatch]);

  const confirmAppointmentStatus = useCallback(
    async (id: number) => {
      const response = await appointmentApi.confirmAppointment(id);

      if (user?.role === "ROLE_ADMIN") {
        await dispatch(fetchAppointments());
      } else {
        await dispatch(fetchMyAppointments());
      }
      await dispatch(fetchMyUpcomingAppointments());

      return response.data;
    },
    [dispatch, user?.role]
  );

  const clearAppointment = useCallback(() => {
    dispatch(clearCurrentAppointment());
  }, [dispatch]);

  const clearError = useCallback(() => {
    dispatch(clearAppointmentsError());
  }, [dispatch]);

  return {
    appointments,
    currentAppointment,
    loading,
    error,
    getAppointments,
    getAppointmentById,
    getAppointmentsByDateRange,
    addAppointment,
    editAppointment,
    removeAppointment,
    rejectAppointment,
    getMyAppointments,
    getMyUpcomingAppointments,
    confirmAppointmentStatus,
    clearAppointment,
    clearError,
  };
};
