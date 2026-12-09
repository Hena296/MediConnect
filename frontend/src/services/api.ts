import type { MedicalRecordRequest } from "../types";
import axios from "axios";
const API_URL = import.meta.env.VITE_API_URL || "/api";

// Regular API instance with authentication
const api = axios.create({
  baseURL: API_URL,
  headers: {
    "Content-Type": "application/json",
  },
  // Disable credentials for CORS requests to avoid preflight issues
  withCredentials: false,
});

// Keep Axios errors intact so callers can inspect status and server response details.
api.interceptors.response.use(
  (response) => response,
  (error) => {
    if (error.response) {
      const data = error.response.data;
      const message =
        data?.error ||
        data?.message ||
        (typeof data === "string" ? data : "The server rejected the request.");
      error.message = message;
    } else if (error.request) {
      error.message = "Unable to connect to the server. Please check that the backend is running.";
    }
    return Promise.reject(error);
  }
);

// Add a request interceptor to add the auth token to requests
api.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem("token");
    if (token) {
      // Ensure headers object exists
      config.headers = config.headers || {};

      // Set Authorization header with Bearer token
      config.headers.Authorization = `Bearer ${token}`;


    }
    return config;
  },
  (error) => Promise.reject(error)
);

export const authApi = {
  register: (userData: {
    firstName: string;
    lastName: string;
    email: string;
    password: string;
  }) => api.post("/auth/register", userData),

  login: (credentials: { email: string; password: string }) =>
    api.post("/auth/login", credentials),

  getProfile: () => api.get("/auth/profile"),

  updateProfile: (userData: {
    firstName?: string;
    lastName?: string;
    phoneNumber?: string;
    address?: string;
  }) => api.put("/auth/profile", userData),
};


export const medicalRecordsApi = {
  getAll: () => api.get("/medical-records"),

  getById: (id: number) => api.get(`/medical-records/${id}`),

  create: (recordData: MedicalRecordRequest) =>
    api.post("/medical-records", recordData),

  update: (
    id: number,
    recordData: Partial<MedicalRecordRequest>
  ) => api.put(`/medical-records/${id}`, recordData),

  delete: (id: number) => api.delete(`/medical-records/${id}`),
};


export const labReportsApi = {
  getAll: () => api.get("/lab-reports"),

  getByPatient: (patientId: number) =>
    api.get(`/lab-reports/patient/${patientId}`),

  getByDoctor: (doctorId: number) => api.get(`/lab-reports/doctor/${doctorId}`),

  getById: (id: number) => api.get(`/lab-reports/${id}`),

  create: (reportData: any, file?: File) => {
    const formData = new FormData();
    formData.append(
      "labReport",
      new Blob([JSON.stringify(reportData)], { type: "application/json" })
    );

    if (file) {
      formData.append("file", file);
    }

    return api.post("/lab-reports", formData, {
      headers: {
        "Content-Type": "multipart/form-data",
      },
    });
  },

  update: (id: number, reportData: any, file?: File) => {
    const formData = new FormData();
    formData.append(
      "labReport",
      new Blob([JSON.stringify(reportData)], { type: "application/json" })
    );

    if (file) {
      formData.append("file", file);
    }

    return api.put(`/lab-reports/${id}`, formData, {
      headers: {
        "Content-Type": "multipart/form-data",
      },
    });
  },

  delete: (id: number) => api.delete(`/lab-reports/${id}`),

  downloadFile: (id: number) =>
    api.get(`/lab-reports/${id}/download`, { responseType: "blob" }),
};

export const prescriptionsApi = {
  getAll: () => api.get("/prescriptions"),

  getById: (id: number) => api.get(`/prescriptions/${id}`),

  create: (prescriptionData: any, file?: File) => {
    if (file) {
      const formData = new FormData();
      formData.append(
        "prescription",
        new Blob([JSON.stringify(prescriptionData)], {
          type: "application/json",
        })
      );
      formData.append("file", file);

      return api.post("/prescriptions", formData, {
        headers: {
          "Content-Type": "multipart/form-data",
        },
      });
    } else {
      return api.post("/prescriptions", prescriptionData);
    }
  },

  update: (id: number, prescriptionData: any, file?: File) => {
    if (file) {
      const formData = new FormData();
      formData.append(
        "prescription",
        new Blob([JSON.stringify(prescriptionData)], {
          type: "application/json",
        })
      );
      formData.append("file", file);

      return api.put(`/prescriptions/${id}`, formData, {
        headers: {
          "Content-Type": "multipart/form-data",
        },
      });
    } else {
      return api.put(`/prescriptions/${id}`, prescriptionData);
    }
  },

  delete: (id: number) => api.delete(`/prescriptions/${id}`),

  downloadFile: (id: number) =>
    api.get(`/prescriptions/${id}/download`, { responseType: "blob" }),
};

export const userApi = {
  getAll: () => api.get("/users"),
  getById: (id: number) => api.get(`/users/${id}`),
  create: (userData: any) => api.post("/users", userData),
  update: (id: number, userData: any) => api.put(`/users/${id}`, userData),
  delete: (id: number) => api.delete(`/users/${id}`),
  // Use the public endpoint for doctors
  getDoctors: () => api.get("/public/doctors"),
  getMyPatients: () => api.get("/users/my-patients"),
};

export const appointmentApi = {
  getAll: () => api.get("/appointments"),
  getById: (id: number) => api.get(`/appointments/${id}`),
  getByDateRange: (start: string, end: string) =>
    api.get(`/appointments/date-range?start=${start}&end=${end}`),
  create: (appointmentData: any) => api.post("/appointments", appointmentData),
  update: (id: number, appointmentData: any) =>
    api.put(`/appointments/${id}`, appointmentData),
  delete: (id: number) => api.delete(`/appointments/${id}`),
  getMyAppointments: () => api.get("/appointments/my-appointments"),
  getMyUpcomingAppointments: () =>
    api.get("/appointments/my-upcoming-appointments"),
  confirmAppointment: (id: number) =>
    api.put(`/appointments/${id}/confirm`, {}),
  rejectAppointment: (id: number, reason: string) =>
    api.put(`/appointments/${id}/reject`, { reason }),
};

export const notificationApi = {
  getAll: () => api.get("/notifications"),
  getUnread: () => api.get("/notifications/unread"),
  countUnread: () => api.get("/notifications/count-unread"),
  getById: (id: number) => api.get(`/notifications/${id}`),
  markAsRead: (id: number) => api.put(`/notifications/${id}/mark-read`, {}),
  markAllAsRead: () => api.put("/notifications/mark-all-read", {}),
};

export const chatbotApi = {
  createSession: () => api.post("/chatbot/sessions"),
  getSessions: () => api.get("/chatbot/sessions"),
  getSession: (sessionId: number) => api.get(`/chatbot/sessions/${sessionId}`),
  sendMessage: (sessionId: number, message: { content: string }) =>
    api.post(`/chatbot/sessions/${sessionId}/messages`, message),
  getChatHistory: (sessionId: number) =>
    api.get(`/chatbot/sessions/${sessionId}/messages`),
  endSession: (sessionId: number) =>
    api.post(`/chatbot/sessions/${sessionId}/end`),
  getConfig: () => api.get("/chatbot/config"),
};

export { api };
export default api;
