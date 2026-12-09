import React, { useEffect, useMemo, useState } from "react";
import {
  Alert,
  Box,
  Button,
  Card,
  CardContent,
  Chip,
  CircularProgress,
  Divider,
  Stack,
  Typography,
} from "@mui/material";
import {
  Notifications as NotificationsIcon,
  Event as EventIcon,
  CheckCircle as CheckCircleIcon,
  Cancel as CancelIcon,
  Info as InfoIcon,
  DoneAll as DoneAllIcon,
} from "@mui/icons-material";
import { format, isValid } from "date-fns";
import { useNavigate } from "react-router-dom";
import { useNotifications } from "../hooks/useNotifications";
import type { Notification, NotificationType } from "../types";
import { useSelector } from "react-redux";
import type { RootState } from "../store";
import { useAppointments } from "../hooks/useAppointments";

const Notifications: React.FC = () => {
  const navigate = useNavigate();
  const user = useSelector((state: RootState) => state.auth.user);
  const { confirmAppointmentStatus, rejectAppointment } = useAppointments();
  const [busyAppointmentId, setBusyAppointmentId] = useState<number | null>(null);
  const [filter, setFilter] = useState<"ALL" | "UNREAD">("ALL");
  const {
    notifications,
    unreadCount,
    loading,
    error,
    getNotifications,
    markAsRead,
    markAllAsRead,
  } = useNotifications();

  useEffect(() => {
    getNotifications();
  }, [getNotifications]);

  const visibleNotifications = useMemo(
    () =>
      filter === "UNREAD"
        ? notifications.filter((notification) => !notification.isRead)
        : notifications,
    [filter, notifications]
  );

  const handleNotificationClick = async (notification: Notification) => {
    if (!notification.isRead) {
      await markAsRead(notification.id);
    }

    if (notification.relatedAppointment) {
      navigate("/appointments");
    }
  };

  const handleApprove = async (event: React.MouseEvent, notification: Notification) => {
    event.stopPropagation();
    const id = notification.relatedAppointment?.id;
    if (!id) return;
    setBusyAppointmentId(id);
    try {
      await confirmAppointmentStatus(id);
      await markAsRead(notification.id);
      await getNotifications();
    } finally { setBusyAppointmentId(null); }
  };

  const handleReject = async (event: React.MouseEvent, notification: Notification) => {
    event.stopPropagation();
    const id = notification.relatedAppointment?.id;
    if (!id) return;
    const reason = window.prompt("Enter a reason for rejecting this appointment:");
    if (reason === null) return;
    setBusyAppointmentId(id);
    try {
      await rejectAppointment(id, reason.trim() || "The doctor is unavailable at the requested time.");
      await markAsRead(notification.id);
      await getNotifications();
    } finally { setBusyAppointmentId(null); }
  };

  const handleMarkAllAsRead = async () => {
    await markAllAsRead();
  };

  const getIcon = (type: NotificationType) => {
    switch (type) {
      case "APPOINTMENT_REQUESTED":
        return <EventIcon color="info" />;
      case "APPOINTMENT_CONFIRMED":
        return <CheckCircleIcon color="success" />;
      case "APPOINTMENT_REJECTED":
      case "APPOINTMENT_CANCELLED":
        return <CancelIcon color="error" />;
      default:
        return <InfoIcon color="action" />;
    }
  };

  const formatCreatedAt = (value: string) => {
    const date = new Date(value);
    return isValid(date) ? format(date, "MMM d, yyyy 'at' h:mm a") : value;
  };

  return (
    <Box sx={{ maxWidth: 1000, mx: "auto", py: 2 }}>
      <Stack
        direction={{ xs: "column", sm: "row" }}
        justifyContent="space-between"
        alignItems={{ xs: "stretch", sm: "center" }}
        spacing={2}
        sx={{ mb: 3 }}
      >
        <Box>
          <Stack direction="row" spacing={1} alignItems="center">
            <NotificationsIcon color="primary" />
            <Typography variant="h4" fontWeight={700}>
              Notifications
            </Typography>
          </Stack>
          <Typography color="text.secondary" sx={{ mt: 0.5 }}>
            View updates about your appointments and account.
          </Typography>
        </Box>
        <Button
          variant="outlined"
          startIcon={<DoneAllIcon />}
          onClick={handleMarkAllAsRead}
          disabled={unreadCount === 0 || loading}
        >
          Mark all as read
        </Button>
      </Stack>

      <Stack direction="row" spacing={1} sx={{ mb: 2 }}>
        <Button
          variant={filter === "ALL" ? "contained" : "outlined"}
          onClick={() => setFilter("ALL")}
        >
          All ({notifications.length})
        </Button>
        <Button
          variant={filter === "UNREAD" ? "contained" : "outlined"}
          onClick={() => setFilter("UNREAD")}
        >
          Unread ({unreadCount})
        </Button>
      </Stack>

      {error && <Alert severity="error" sx={{ mb: 2 }}>{error}</Alert>}

      {loading && notifications.length === 0 ? (
        <Box sx={{ display: "flex", justifyContent: "center", py: 6 }}>
          <CircularProgress />
        </Box>
      ) : visibleNotifications.length === 0 ? (
        <Card variant="outlined">
          <CardContent sx={{ textAlign: "center", py: 6 }}>
            <NotificationsIcon color="disabled" sx={{ fontSize: 42, mb: 1 }} />
            <Typography variant="h6">{filter === "UNREAD" ? "You're all caught up" : "No notifications yet"}</Typography>
            <Typography color="text.secondary">
              {filter === "UNREAD"
                ? "You don't have any unread notifications."
                : "New appointment and account updates will appear here."}
            </Typography>
          </CardContent>
        </Card>
      ) : (
        <Card variant="outlined">
          {visibleNotifications.map((notification, index) => (
            <React.Fragment key={notification.id}>
              <Box
                role="button"
                tabIndex={0}
                onClick={() => void handleNotificationClick(notification)}
                onKeyDown={(event) => {
                  if (event.key === "Enter" || event.key === " ") {
                    event.preventDefault();
                    void handleNotificationClick(notification);
                  }
                }}
                sx={{
                  display: "flex",
                  alignItems: "flex-start",
                  gap: 2,
                  p: 2.5,
                  cursor: "pointer",
                  bgcolor: notification.isRead ? "background.paper" : "action.hover",
                  "&:hover": { bgcolor: "action.selected" },
                  outline: "none",
                }}
              >
                <Box sx={{ pt: 0.3 }}>{getIcon(notification.type)}</Box>
                <Box sx={{ flex: 1, minWidth: 0 }}>
                  <Stack
                    direction={{ xs: "column", sm: "row" }}
                    spacing={1}
                    alignItems={{ xs: "flex-start", sm: "center" }}
                  >
                    <Typography fontWeight={notification.isRead ? 500 : 700}>
                      {notification.title}
                    </Typography>
                    {!notification.isRead && (
                      <Chip label="New" color="primary" size="small" />
                    )}
                  </Stack>
                  <Typography color="text.secondary" sx={{ mt: 0.5 }}>
                    {notification.message}
                  </Typography>
                  <Typography variant="caption" color="text.secondary" display="block" sx={{ mt: 1 }}>
                    {formatCreatedAt(notification.createdAt)}
                  </Typography>
                </Box>
                {user?.role === "ROLE_DOCTOR" &&
                  notification.type === "APPOINTMENT_REQUESTED" &&
                  notification.relatedAppointment && (
                    <Stack spacing={1} sx={{ ml: 1 }}>
                      <Button size="small" variant="contained" color="success"
                        disabled={busyAppointmentId === notification.relatedAppointment.id}
                        onClick={(event) => void handleApprove(event, notification)}>Approve</Button>
                      <Button size="small" variant="outlined" color="error"
                        disabled={busyAppointmentId === notification.relatedAppointment.id}
                        onClick={(event) => void handleReject(event, notification)}>Reject</Button>
                    </Stack>
                  )}
                {!notification.isRead && (
                  <Button
                    size="small"
                    onClick={(event) => {
                      event.stopPropagation();
                      void markAsRead(notification.id);
                    }}
                  >
                    Mark read
                  </Button>
                )}
              </Box>
              {index < visibleNotifications.length - 1 && <Divider />}
            </React.Fragment>
          ))}
        </Card>
      )}
    </Box>
  );
};

export default Notifications;
