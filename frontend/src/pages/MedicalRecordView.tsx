
import React, { useEffect } from "react";
import { useNavigate, useParams } from "react-router-dom";
import { useSelector } from "react-redux";
import type { RootState } from "../store";
import { useMedicalRecords } from "../hooks/useMedicalRecords";
import {
  Box,
  Grid,
  Typography,
  CircularProgress,
  Paper,
  Divider,
  Button,
  Chip,
  Alert,
  List,
  ListItem,
  ListItemText,
  ListItemIcon,
} from "@mui/material";
import {
  ArrowBack as ArrowBackIcon,
  Edit as EditIcon,
  MedicalServices as MedicalServicesIcon,
  Science as ScienceIcon,
  Medication as MedicationIcon,
  Person as PersonIcon,
  CalendarToday as CalendarTodayIcon,
  Notes as NotesIcon,
} from "@mui/icons-material";
import {
  StyledCard,
  GradientTypography,
  GradientButton,
} from "../styles/shared";

const MedicalRecordView: React.FC = () => {
  const { id } = useParams<{ id: string }>();
  const navigate = useNavigate();

  const { user } = useSelector((state: RootState) => state.auth);

  const { currentRecord, loading, error, getRecordById, clearRecord } =
    useMedicalRecords();

  useEffect(() => {
    if (id) {
      const recordId = Number(id);

      if (Number.isInteger(recordId) && recordId > 0) {
        getRecordById(recordId);
      }
    }

    return () => {
      clearRecord();
    };
  }, [id, getRecordById, clearRecord]);

  const canEdit =
    user?.role === "ROLE_ADMIN" || user?.role === "ROLE_DOCTOR";

  if (loading) {
    return (
      <Grid
        container
        justifyContent="center"
        alignItems="center"
        sx={{ minHeight: "200px" }}
      >
        <CircularProgress />
      </Grid>
    );
  }

  if (error) {
    return (
      <Grid container spacing={3}>
        <Grid item xs={12}>
          <Alert severity="error">{error}</Alert>
        </Grid>
      </Grid>
    );
  }

  if (!currentRecord) {
    return (
      <Grid container spacing={3}>
        <Grid item xs={12}>
          <Alert severity="warning">Medical record not found</Alert>
        </Grid>
      </Grid>
    );
  }

  const createdAt = currentRecord.createdAt
    ? new Date(currentRecord.createdAt).toLocaleString()
    : "Unavailable";

  const updatedAt = currentRecord.updatedAt
    ? new Date(currentRecord.updatedAt).toLocaleString()
    : "Unavailable";

  const getDoctorName = () => {
    const doctor = currentRecord.doctor;

    if (typeof doctor === "number") {
      return `Doctor ID: ${doctor}`;
    }

    if (doctor?.firstName) {
      return `${doctor.firstName} ${doctor.lastName}`;
    }

    if (doctor?.id) {
      return `Doctor ID: ${doctor.id}`;
    }

    return "Unknown Doctor";
  };

  const getPatientName = () => {
    const patient = currentRecord.patient;

    if (typeof patient === "number") {
      return `Patient ID: ${patient}`;
    }

    if (patient?.firstName) {
      return `${patient.firstName} ${patient.lastName}`;
    }

    if (patient?.id) {
      return `Patient ID: ${patient.id}`;
    }

    return "Unknown Patient";
  };

  return (
    <Grid container spacing={3}>
      <Grid item xs={12}>
        <Box display="flex" alignItems="center" justifyContent="space-between">
          <Box display="flex" alignItems="center">
            <Button
              startIcon={<ArrowBackIcon />}
              onClick={() => navigate("/medical-records")}
              sx={{ mr: 2 }}
            >
              Back
            </Button>

            <GradientTypography variant="h4">
              Medical Record Details
            </GradientTypography>
          </Box>

          {canEdit && (
            <GradientButton
              startIcon={<EditIcon />}
              onClick={() => navigate(`/medical-records/edit/${id}`)}
            >
              Edit
            </GradientButton>
          )}
        </Box>
      </Grid>

      <Grid item xs={12}>
        <StyledCard>
          <Grid container spacing={3}>
            <Grid item xs={12}>
              <Box
                display="flex"
                justifyContent="space-between"
                alignItems="center"
              >
                <Typography variant="h5" fontWeight="bold">
                  Diagnosis
                </Typography>

                <Chip
                  icon={<CalendarTodayIcon />}
                  label={`Created: ${createdAt}`}
                  variant="outlined"
                />
              </Box>

              <Divider sx={{ my: 2 }} />

              <Typography variant="body1" paragraph>
                {currentRecord.diagnosis}
              </Typography>
            </Grid>

            <Grid item xs={12} md={6}>
              <Paper elevation={1} sx={{ p: 2, height: "100%" }}>
                <Typography variant="h6" fontWeight="bold" gutterBottom>
                  <PersonIcon sx={{ mr: 1, verticalAlign: "middle" }} />
                  Patient
                </Typography>

                <Typography variant="body1">
                  {getPatientName()}
                </Typography>
              </Paper>
            </Grid>

            <Grid item xs={12} md={6}>
              <Paper elevation={1} sx={{ p: 2, height: "100%" }}>
                <Typography variant="h6" fontWeight="bold" gutterBottom>
                  <MedicalServicesIcon
                    sx={{ mr: 1, verticalAlign: "middle" }}
                  />
                  Doctor
                </Typography>

                <Typography variant="body1">
                  {getDoctorName()}
                </Typography>
              </Paper>
            </Grid>

            <Grid item xs={12}>
              <Typography variant="h6" fontWeight="bold" gutterBottom>
                Treatment Plan
              </Typography>

              <Paper elevation={1} sx={{ p: 2 }}>
                <Typography variant="body1" paragraph>
                  {currentRecord.treatment}
                </Typography>
              </Paper>
            </Grid>

            {currentRecord.notes && (
              <Grid item xs={12}>
                <Typography variant="h6" fontWeight="bold" gutterBottom>
                  <NotesIcon sx={{ mr: 1, verticalAlign: "middle" }} />
                  Notes
                </Typography>

                <Paper elevation={1} sx={{ p: 2 }}>
                  <Typography variant="body1" paragraph>
                    {currentRecord.notes}
                  </Typography>
                </Paper>
              </Grid>
            )}

            {currentRecord.prescriptions &&
              currentRecord.prescriptions.length > 0 && (
                <Grid item xs={12}>
                  <Typography variant="h6" fontWeight="bold" gutterBottom>
                    <MedicationIcon sx={{ mr: 1, verticalAlign: "middle" }} />
                    Prescriptions
                  </Typography>

                  <Paper elevation={1} sx={{ p: 2 }}>
                    <List>
                      {currentRecord.prescriptions.map((prescription) => (
                        <ListItem key={prescription.id}>
                          <ListItemIcon>
                            <MedicationIcon />
                          </ListItemIcon>

                          <ListItemText
                            primary={prescription.medicationName}
                            secondary={`${prescription.dosage} - ${prescription.instructions}`}
                          />
                        </ListItem>
                      ))}
                    </List>
                  </Paper>
                </Grid>
              )}

            {currentRecord.labReports &&
              currentRecord.labReports.length > 0 && (
                <Grid item xs={12}>
                  <Typography variant="h6" fontWeight="bold" gutterBottom>
                    <ScienceIcon sx={{ mr: 1, verticalAlign: "middle" }} />
                    Lab Reports
                  </Typography>

                  <Paper elevation={1} sx={{ p: 2 }}>
                    <List>
                      {currentRecord.labReports.map((report) => (
                        <ListItem key={report.id}>
                          <ListItemIcon>
                            <ScienceIcon />
                          </ListItemIcon>

                          <ListItemText
                            primary={report.testName}
                            secondary={`Date: ${
                              report.reportDate || report.testDate
                                ? new Date(
                                    report.reportDate || report.testDate
                                  ).toLocaleDateString()
                                : "Unavailable"
                            }`}
                          />
                        </ListItem>
                      ))}
                    </List>
                  </Paper>
                </Grid>
              )}

            <Grid item xs={12}>
              <Box display="flex" justifyContent="flex-end" mt={2}>
                <Typography variant="caption" color="text.secondary">
                  Last updated: {updatedAt}
                </Typography>
              </Box>
            </Grid>
          </Grid>
        </StyledCard>
      </Grid>
    </Grid>
  );
};

export default MedicalRecordView;
