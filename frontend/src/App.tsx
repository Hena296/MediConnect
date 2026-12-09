import "./styles/global.css";
import { ThemeProvider, CssBaseline, Box, CircularProgress } from "@mui/material";
import { Routes, Route, Navigate } from "react-router-dom";
import { useEffect, useRef } from "react";
import { useSelector } from "react-redux";
import { useAppDispatch } from "./hooks/useAppDispatch";
import { getProfile, markAuthInitialized } from "./store/slices/authSlice";
import { RootState } from "./store";
import type { User } from "./types";
import theme from "./theme";
import Layout from "./components/Layout";
import Login from "./pages/Login";
import Register from "./pages/Register";
import Dashboard from "./pages/Dashboard";
import Profile from "./pages/Profile";
import MedicalRecords from "./pages/MedicalRecords";
import MedicalRecordForm from "./pages/MedicalRecordForm";
import MedicalRecordView from "./pages/MedicalRecordView";
import LabReports from "./pages/LabReports";
import LabReportForm from "./pages/LabReportForm";
import LabReportView from "./pages/LabReportView";
import Prescriptions from "./pages/Prescriptions";
import PrescriptionForm from "./pages/PrescriptionForm";
import PrescriptionView from "./pages/PrescriptionView";
import Users from "./pages/Users";
import Appointments from "./pages/Appointments";
import AssignedPatients from "./pages/AssignedPatients";
import Notifications from "./pages/Notifications";

type AppRole = User["role"];

const RoleRoute = ({
  allowedRoles,
  children,
}: {
  allowedRoles: AppRole[];
  children: React.ReactNode;
}) => {
  const user = useSelector((state: RootState) => state.auth.user);

  if (!user || !allowedRoles.includes(user.role)) {
    return <Navigate to="/dashboard" replace />;
  }

  return <>{children}</>;
};

const CLINICAL_ROLES: AppRole[] = ["ROLE_DOCTOR", "ROLE_ADMIN"];

const PrivateRoute = ({ children }: { children: React.ReactNode }) => {
  const { isAuthenticated, token, authInitialized } = useSelector(
    (state: RootState) => state.auth
  );

  if (!authInitialized) {
    return (
      <Box sx={{ minHeight: "100vh", display: "grid", placeItems: "center" }}>
        <CircularProgress aria-label="Restoring session" />
      </Box>
    );
  }

  if (!isAuthenticated || !token) {
    return <Navigate to="/login" replace />;
  }

  return <>{children}</>;
};

const App = () => {
  const dispatch = useAppDispatch();
  const token = useSelector((state: RootState) => state.auth.token);
  const checkedToken = useRef<string | null | undefined>(undefined);

  useEffect(() => {
    if (checkedToken.current === token) return;
    checkedToken.current = token;

    if (token) {
      dispatch(getProfile());
    } else {
      dispatch(markAuthInitialized());
    }
  }, [dispatch, token]);

  return (
    <ThemeProvider theme={theme}>
      <CssBaseline />
      <Routes>
        <Route path="/login" element={<Login />} />
        <Route path="/register" element={<Register />} />
        <Route
          path="/"
          element={
            <PrivateRoute>
              <Layout />
            </PrivateRoute>
          }
        >
          <Route path="notifications" element={<Notifications />} />
          <Route index element={<Navigate to="/dashboard" replace />} />
          <Route path="dashboard" element={<Dashboard />} />
          <Route path="profile" element={<Profile />} />
          <Route
            path="assigned-patients"
            element={<RoleRoute allowedRoles={["ROLE_DOCTOR"]}><AssignedPatients /></RoleRoute>}
          />
          <Route path="medical-records" element={<MedicalRecords />} />
          <Route
            path="medical-records/new"
            element={<RoleRoute allowedRoles={CLINICAL_ROLES}><MedicalRecordForm /></RoleRoute>}
          />
          <Route
            path="medical-records/edit/:id"
            element={<RoleRoute allowedRoles={CLINICAL_ROLES}><MedicalRecordForm /></RoleRoute>}
          />
          <Route path="medical-records/:id" element={<MedicalRecordView />} />
          <Route path="lab-reports" element={<LabReports />} />
          <Route
            path="lab-reports/new"
            element={<RoleRoute allowedRoles={CLINICAL_ROLES}><LabReportForm /></RoleRoute>}
          />
          <Route
            path="lab-reports/edit/:id"
            element={<RoleRoute allowedRoles={CLINICAL_ROLES}><LabReportForm /></RoleRoute>}
          />
          <Route path="lab-reports/:id" element={<LabReportView />} />
          <Route path="prescriptions" element={<Prescriptions />} />
          <Route
            path="prescriptions/new"
            element={<RoleRoute allowedRoles={CLINICAL_ROLES}><PrescriptionForm /></RoleRoute>}
          />
          <Route
            path="prescriptions/edit/:id"
            element={<RoleRoute allowedRoles={CLINICAL_ROLES}><PrescriptionForm /></RoleRoute>}
          />
          <Route path="prescriptions/:id" element={<PrescriptionView />} />
          <Route path="appointments" element={<Appointments />} />
          <Route
            path="users"
            element={<RoleRoute allowedRoles={["ROLE_ADMIN"]}><Users /></RoleRoute>}
          />
        </Route>
      </Routes>
    </ThemeProvider>
  );
};

export default App;
