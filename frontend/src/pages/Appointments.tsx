
import React, { useState, useEffect, useCallback } from "react";

import {
  Box,
  Grid,
  Typography,
  Button,
  Dialog,
  DialogContent,
  DialogTitle,
  DialogActions,
  Tabs,
  Tab,
  Paper,
  Chip,
  IconButton,
  Tooltip,
  CircularProgress,
  Alert,
  TextField,
} from "@mui/material";

import {
  Add as AddIcon,
  Event as EventIcon,
  List as ListIcon,
  Edit as EditIcon,
  Delete as DeleteIcon,
  VideoCall as VideoCallIcon,
} from "@mui/icons-material";

import { motion } from "framer-motion";
import { useSelector } from "react-redux";
import { format } from "date-fns";

import type { RootState } from "../store";
import type { Appointment } from "../types";

import { useAppointments } from "../hooks/useAppointments";

import AppointmentCalendar from "../components/AppointmentCalendar";
import AppointmentForm from "../components/AppointmentForm";
import AppointmentActions from "../components/AppointmentActions";
import NotificationCenter from "../components/NotificationCenter";

import {
  StyledTableContainer,
  StyledTable,
  StyledTableHead,
  StyledTableRow,
  StyledTableCell,
  StyledTableBody,
  GradientTypography,
} from "../styles/shared";

const Appointments: React.FC = () => {
  const [view, setView] = useState<"calendar" | "list">("calendar");
  const [openForm, setOpenForm] = useState(false);

  const [selectedAppointment, setSelectedAppointment] =
    useState<Appointment | null>(null);

  const [confirmDelete, setConfirmDelete] = useState<number | null>(null);

  const [rejectDialog, setRejectDialog] = useState<{
    open: boolean;
    appointmentId: number | null;
    reason: string;
  }>({
    open: false,
    appointmentId: null,
    reason: "",
  });

  const { user } = useSelector((state: RootState) => state.auth);

  const {
    appointments,
    loading,
    error,
    getAppointments,
    getMyUpcomingAppointments,
    removeAppointment,
    confirmAppointmentStatus,
    rejectAppointment,
  } = useAppointments();

  const userRole = user?.role;

  // Load appointments according to the user's role.
  const loadAppointments = useCallback(() => {
    if (userRole === "ROLE_ADMIN") {
      getAppointments();
    } else {
      getMyUpcomingAppointments();
    }
  }, [userRole, getAppointments, getMyUpcomingAppointments]);

  useEffect(() => {
  if (!user?.id) return;

    loadAppointments();

    const interval = window.setInterval(() => {
      loadAppointments();
    }, 60000);

    return () => window.clearInterval(interval);
  }, [user?.id, loadAppointments]);

  const handleCreateAppointment = () => {
    setSelectedAppointment(null);
    setOpenForm(true);
  };

  const handleEditAppointment = (appointment: Appointment) => {
    setSelectedAppointment(appointment);
    setOpenForm(true);
  };

  const handleDeleteAppointment = async (id: number) => {
    if (confirmDelete === id) {
      await removeAppointment(id);
      setConfirmDelete(null);
    } else {
      setConfirmDelete(id);

      window.setTimeout(() => {
        setConfirmDelete((current) => (current === id ? null : current));
      }, 3000);
    }
  };

  const handleConfirmAppointment = async (id: number) => {
    try {
      await confirmAppointmentStatus(id);
      window.alert(
        "Appointment approved successfully. The patient has been notified."
      );
      loadAppointments();
    } catch {
      window.alert("Failed to approve appointment. Please try again.");
    }
  };

  const handleRejectAppointment = (id: number) => {
    setRejectDialog({
      open: true,
      appointmentId: id,
      reason: "",
    });
  };

  const handleCloseRejectDialog = () => {
    setRejectDialog({
      open: false,
      appointmentId: null,
      reason: "",
    });
  };

  const handleRejectConfirm = async () => {
    const appointmentId = rejectDialog.appointmentId;
    const reason = rejectDialog.reason.trim();

    if (appointmentId === null || !reason) return;

    try {
      await rejectAppointment(appointmentId, reason);

      window.alert(
        "Appointment rejected successfully. The patient has been notified."
      );

      handleCloseRejectDialog();
      loadAppointments();
    } catch {
      window.alert("Failed to reject appointment. Please try again.");
    }
  };

  const handleFormSuccess = () => {
    setOpenForm(false);
    loadAppointments();
  };

  const getStatusChip = (status: string) => {
    switch (String(status).toUpperCase()) {
      case "APPROVED":
        return <Chip label="Approved" color="success" size="small" />;

      case "PENDING":
        return <Chip label="Pending" color="warning" size="small" />;

      case "CANCELLED":
        return <Chip label="Cancelled" color="error" size="small" />;

      case "COMPLETED":
        return <Chip label="Completed" color="info" size="small" />;

      default:
        return <Chip label={status} size="small" />;
    }
  };

  if (loading && appointments.length === 0) {
    return (
      <Box
        display="flex"
        justifyContent="center"
        alignItems="center"
        minHeight={400}
      >
        <CircularProgress />
      </Box>
    );
  }

  return (
    <motion.div
      initial={{ opacity: 0, y: 20 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.5 }}
    >
      <Grid container spacing={3}>
        <Grid item xs={12}>
          <Box
            display="flex"
            justifyContent="space-between"
            alignItems="center"
            flexWrap="wrap"
            gap={2}
          >
            <GradientTypography variant="h4" gutterBottom>
              <EventIcon sx={{ mr: 1, verticalAlign: "middle" }} />
              Appointments
            </GradientTypography>

            <Box display="flex" gap={1} flexWrap="wrap">
              <Button
                variant="contained"
                startIcon={<AddIcon />}
                onClick={handleCreateAppointment}
              >
                New Appointment
              </Button>

              <Button
                variant="outlined"
                onClick={() => {
                  loadAppointments();
                  setView("list");
                }}
              >
                Refresh Appointments
              </Button>
            </Box>
          </Box>
        </Grid>

        {error && (
          <Grid item xs={12}>
            <Alert severity="error">{error}</Alert>
          </Grid>
        )}

        <Grid item xs={12}>
          <Paper elevation={3} sx={{ p: 2 }}>
            <Tabs
              value={view}
              onChange={(_, newValue) => setView(newValue)}
              indicatorColor="primary"
              textColor="primary"
              centered
            >
              <Tab
                icon={<EventIcon />}
                label="Calendar View"
                value="calendar"
              />

              <Tab
                icon={<ListIcon />}
                label="List View"
                value="list"
              />
            </Tabs>
          </Paper>
        </Grid>

        <Grid item xs={12}>
          {view === "calendar" ? (
            <Paper elevation={3} sx={{ p: 3 }}>
              <AppointmentCalendar
                onSelectAppointment={handleEditAppointment}
              />
            </Paper>
          ) : (
            <Paper elevation={3} sx={{ p: 3 }}>
              <Typography variant="h6" gutterBottom>
                Upcoming Appointments ({appointments.length})
              </Typography>

              <StyledTableContainer>
                <StyledTable>
                  <StyledTableHead>
                    <StyledTableRow>
                      <StyledTableCell>Date & Time</StyledTableCell>
                      <StyledTableCell>Title</StyledTableCell>

                      {userRole !== "ROLE_PATIENT" && (
                        <StyledTableCell>Patient</StyledTableCell>
                      )}

                      {userRole !== "ROLE_DOCTOR" && (
                        <StyledTableCell>Doctor</StyledTableCell>
                      )}

                      <StyledTableCell>Status</StyledTableCell>
                      <StyledTableCell>Type</StyledTableCell>
                      <StyledTableCell align="right">
                        Actions
                      </StyledTableCell>
                    </StyledTableRow>
                  </StyledTableHead>

                  <StyledTableBody>
                    {appointments.length === 0 ? (
                      <StyledTableRow>
                        <StyledTableCell colSpan={7} align="center">
                          No appointments found
                        </StyledTableCell>
                      </StyledTableRow>
                    ) : (
                      appointments.map((appointment) => (
                        <StyledTableRow key={appointment.id}>
                          <StyledTableCell>
                            {format(
                              new Date(appointment.appointmentDateTime),
                              "MMM d, yyyy h:mm a"
                            )}
                          </StyledTableCell>

                          <StyledTableCell>
                            {appointment.title}
                          </StyledTableCell>

                          {userRole !== "ROLE_PATIENT" && (
                            <StyledTableCell>
                              {typeof appointment.patient === "object"
                                ? `${appointment.patient.firstName} ${appointment.patient.lastName}`
                                : "Patient"}
                            </StyledTableCell>
                          )}

                          {userRole !== "ROLE_DOCTOR" && (
                            <StyledTableCell>
                              {typeof appointment.doctor === "object"
                                ? `Dr. ${appointment.doctor.firstName} ${appointment.doctor.lastName}`
                                : "Doctor"}
                            </StyledTableCell>
                          )}

                          <StyledTableCell>
                            {getStatusChip(appointment.status)}
                          </StyledTableCell>

                          <StyledTableCell>
                            {appointment.isVideoConsultation ? (
                              <Chip
                                icon={<VideoCallIcon />}
                                label="Video"
                                size="small"
                                color="primary"
                                variant="outlined"
                              />
                            ) : (
                              <Chip
                                label="In-person"
                                size="small"
                                variant="outlined"
                              />
                            )}
                          </StyledTableCell>

                          <StyledTableCell align="right">
                            <Tooltip title="Edit">
                              <IconButton
                                size="small"
                                onClick={() =>
                                  handleEditAppointment(appointment)
                                }
                                sx={{ mr: 1 }}
                              >
                                <EditIcon />
                              </IconButton>
                            </Tooltip>

                            <AppointmentActions
                              appointmentId={appointment.id}
                              status={appointment.status}
                              userRole={userRole}
                              onApprove={handleConfirmAppointment}
                              onReject={handleRejectAppointment}
                            />

                            {(userRole === "ROLE_DOCTOR" ||
                              userRole === "ROLE_ADMIN") && (
                              <Tooltip
                                title={
                                  confirmDelete === appointment.id
                                    ? "Click again to confirm"
                                    : "Delete"
                                }
                              >
                                <IconButton
                                  size="small"
                                  color="error"
                                  onClick={() =>
                                    handleDeleteAppointment(appointment.id)
                                  }
                                >
                                  <DeleteIcon />
                                </IconButton>
                              </Tooltip>
                            )}
                          </StyledTableCell>
                        </StyledTableRow>
                      ))
                    )}
                  </StyledTableBody>
                </StyledTable>
              </StyledTableContainer>
            </Paper>
          )}
        </Grid>
      </Grid>

      <Dialog
        open={openForm}
        onClose={() => setOpenForm(false)}
        maxWidth="md"
        fullWidth
      >
        <DialogContent>
          <AppointmentForm
            appointment={selectedAppointment || undefined}
            onSuccess={handleFormSuccess}
            onCancel={() => setOpenForm(false)}
          />
        </DialogContent>
      </Dialog>

      <Dialog
        open={rejectDialog.open}
        onClose={handleCloseRejectDialog}
        maxWidth="sm"
        fullWidth
      >
        <DialogTitle>Reject Appointment</DialogTitle>

        <DialogContent>
          <Box sx={{ mt: 2 }}>
            <TextField
              fullWidth
              label="Reason for rejection"
              value={rejectDialog.reason}
              onChange={(e) =>
                setRejectDialog((current) => ({
                  ...current,
                  reason: e.target.value,
                }))
              }
              multiline
              rows={4}
              placeholder="Please provide a reason for rejecting this appointment"
              required
            />
          </Box>
        </DialogContent>

        <DialogActions>
          <Button onClick={handleCloseRejectDialog}>
            Cancel
          </Button>

          <Button
            onClick={handleRejectConfirm}
            color="error"
            variant="contained"
            disabled={!rejectDialog.reason.trim()}
          >
            Reject Appointment
          </Button>
        </DialogActions>
      </Dialog>

      <Box sx={{ position: "fixed", top: 70, right: 20, zIndex: 1000 }}>
        <NotificationCenter />
      </Box>
    </motion.div>
  );
};

export default Appointments;
