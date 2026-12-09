
import React, { useState, useEffect } from "react";
import { useNavigate, useParams } from "react-router-dom";
import { useSelector } from "react-redux";
import type { RootState } from "../store";
import { useMedicalRecords } from "../hooks/useMedicalRecords";
import { toast } from "react-toastify";

import {
  Box,
  Grid,
  TextField,
  Button,
  CircularProgress,
  FormControl,
  InputLabel,
  Select,
  MenuItem,
  Alert,
} from "@mui/material";

import {
  Save as SaveIcon,
  ArrowBack as ArrowBackIcon,
} from "@mui/icons-material";

import type { User, MedicalRecordRequest } from "../types";
import { userApi } from "../services/api";

import {
  StyledCard,
  GradientTypography,
  GradientButton,
} from "../styles/shared";

const MedicalRecordForm: React.FC = () => {
  const { id } = useParams<{ id: string }>();
  const isEditMode = Boolean(id && id !== "new");
  const navigate = useNavigate();

  const { user } = useSelector((state: RootState) => state.auth);
  const userRole = user?.role;

  const {
    currentRecord,
    loading: recordLoading,
    error: recordError,
    getRecordById,
    createRecord,
    updateRecord,
    clearRecord,
  } = useMedicalRecords();

  const [usersLoading, setUsersLoading] = useState(false);
  const [usersError, setUsersError] = useState<string | null>(null);

  const [patients, setPatients] = useState<User[]>([]);
  const [doctors, setDoctors] = useState<User[]>([]);

  const [diagnosis, setDiagnosis] = useState("");
  const [treatment, setTreatment] = useState("");
  const [notes, setNotes] = useState("");

  const [patientId, setPatientId] = useState<number | "">("");
  const [doctorId, setDoctorId] = useState<number | "">("");

  const [formError, setFormError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  // Load patients and doctors based on the logged-in user's role.
  useEffect(() => {
    let active = true;

    const loadAssignableUsers = async () => {
      setUsersLoading(true);
      setUsersError(null);

      try {
        if (userRole === "ROLE_DOCTOR") {
          const response = await userApi.getMyPatients();

          if (!active) return;

          setPatients(response.data);
          setDoctorId(user?.id ?? "");
        } else if (userRole === "ROLE_ADMIN") {
          const response = await userApi.getAll();

          if (!active) return;

          const allUsers = response.data as User[];

          setPatients(
            allUsers.filter(
              (account) => account.role === "ROLE_PATIENT"
            )
          );

          setDoctors(
            allUsers.filter(
              (account) => account.role === "ROLE_DOCTOR"
            )
          );
        }
      } catch (error) {
        if (!active) return;

        setUsersError(
          error instanceof Error
            ? error.message
            : "Unable to load patient and doctor options"
        );
      } finally {
        if (active) {
          setUsersLoading(false);
        }
      }
    };

    loadAssignableUsers();

    if (isEditMode && id) {
      getRecordById(Number(id));
    } else {
      clearRecord();
    }

    return () => {
      active = false;
      clearRecord();
    };
  }, [
    isEditMode,
    id,
    getRecordById,
    clearRecord,
    user?.id,
    userRole,
  ]);

  // Populate the form when editing an existing record.
  useEffect(() => {
    if (currentRecord && isEditMode) {
      setDiagnosis(currentRecord.diagnosis || "");
      setTreatment(currentRecord.treatment || "");
      setNotes(currentRecord.notes || "");

      if (userRole === "ROLE_DOCTOR") {
        setDoctorId(user?.id ?? "");
      } else {
        setDoctorId(currentRecord.doctor?.id ?? "");
      }

      const patient = currentRecord.patient;

      if (patient) {
        setPatientId(patient.id);

        setPatients((existing) => {
          const alreadyExists = existing.some(
            (item) => item.id === patient.id
          );

          return alreadyExists ? existing : [...existing, patient];
        });
      }
    } else if (!isEditMode && user) {
      if (userRole === "ROLE_DOCTOR") {
        setDoctorId(user.id);
      }
    }
  }, [currentRecord, isEditMode, user, userRole]);

  const handleSubmit = async (e: React.FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    setFormError(null);

    if (!diagnosis.trim()) {
      setFormError("Diagnosis is required");
      return;
    }

    if (!treatment.trim()) {
      setFormError("Treatment is required");
      return;
    }

    if (!patientId) {
      setFormError("Patient is required");
      return;
    }

    if (!doctorId) {
      setFormError("Doctor is required");
      return;
    }

    try {
      setSubmitting(true);

      const recordData: MedicalRecordRequest = {
        diagnosis: diagnosis.trim(),
        treatment: treatment.trim(),
        notes: notes.trim(),
        patient: { id: Number(patientId) },
        doctor: { id: Number(doctorId) },
      };

      const success =
        isEditMode && id
          ? await updateRecord(Number(id), recordData)
          : await createRecord(recordData);

      if (success) {
        toast.success(
          isEditMode
            ? "Medical record updated successfully"
            : "Medical record created successfully"
        );

        navigate("/medical-records");
      } else {
        setFormError(
          isEditMode
            ? "Failed to update medical record"
            : "Failed to create medical record"
        );
      }
    } catch (error) {
      setFormError(
        `Failed to save medical record: ${
          error instanceof Error ? error.message : "Unknown error"
        }`
      );
    } finally {
      setSubmitting(false);
    }
  };

  if (recordLoading || usersLoading) {
    return (
      <Grid
        container
        justifyContent="center"
        alignItems="center"
        style={{ minHeight: "200px" }}
      >
        <CircularProgress />
      </Grid>
    );
  }

  return (
    <Grid container spacing={3}>
      <Grid item xs={12}>
        <Box display="flex" alignItems="center">
          <Button
            startIcon={<ArrowBackIcon />}
            onClick={() => navigate("/medical-records")}
            sx={{ mr: 2 }}
          >
            Back
          </Button>

          <GradientTypography variant="h4">
            {isEditMode ? "Edit Medical Record" : "New Medical Record"}
          </GradientTypography>
        </Box>
      </Grid>

      {(recordError || usersError || formError) && (
        <Grid item xs={12}>
          <Alert severity="error">
            {formError || recordError || usersError}
          </Alert>
        </Grid>
      )}

      <Grid item xs={12}>
        <StyledCard>
          <Box component="form" onSubmit={handleSubmit}>
            <Grid container spacing={3}>
              <Grid item xs={12} md={6}>
                <FormControl fullWidth required>
                  <InputLabel id="patient-label">
                    Patient
                  </InputLabel>

                  <Select
                    labelId="patient-label"
                    value={patientId}
                    onChange={(e) =>
                      setPatientId(
                        e.target.value === ""
                          ? ""
                          : Number(e.target.value)
                      )
                    }
                    label="Patient"
                    disabled={submitting}
                  >
                    {patients.map((patient) => (
                      <MenuItem key={patient.id} value={patient.id}>
                        {patient.firstName} {patient.lastName} (
                        {patient.email})
                      </MenuItem>
                    ))}
                  </Select>
                </FormControl>
              </Grid>

              {userRole === "ROLE_ADMIN" && (
                <Grid item xs={12} md={6}>
                  <FormControl fullWidth required>
                    <InputLabel id="doctor-label">
                      Doctor
                    </InputLabel>

                    <Select
                      labelId="doctor-label"
                      value={doctorId}
                      onChange={(e) =>
                        setDoctorId(
                          e.target.value === ""
                            ? ""
                            : Number(e.target.value)
                        )
                      }
                      label="Doctor"
                      disabled={submitting}
                    >
                      {doctors.map((doctor) => (
                        <MenuItem key={doctor.id} value={doctor.id}>
                          {doctor.firstName} {doctor.lastName} (
                          {doctor.email})
                        </MenuItem>
                      ))}
                    </Select>
                  </FormControl>
                </Grid>
              )}

              <Grid item xs={12}>
                <TextField
                  fullWidth
                  label="Diagnosis"
                  value={diagnosis}
                  onChange={(e) => setDiagnosis(e.target.value)}
                  required
                  multiline
                  rows={2}
                  disabled={submitting}
                />
              </Grid>

              <Grid item xs={12}>
                <TextField
                  fullWidth
                  label="Treatment"
                  value={treatment}
                  onChange={(e) => setTreatment(e.target.value)}
                  required
                  multiline
                  rows={3}
                  disabled={submitting}
                />
              </Grid>

              <Grid item xs={12}>
                <TextField
                  fullWidth
                  label="Notes"
                  value={notes}
                  onChange={(e) => setNotes(e.target.value)}
                  multiline
                  rows={3}
                  disabled={submitting}
                />
              </Grid>

              <Grid item xs={12}>
                <Box display="flex" justifyContent="flex-end" mt={2}>
                  <Button
                    variant="outlined"
                    onClick={() => navigate("/medical-records")}
                    sx={{ mr: 2 }}
                    disabled={submitting}
                  >
                    Cancel
                  </Button>

                  <GradientButton
                    type="submit"
                    startIcon={<SaveIcon />}
                    disabled={submitting}
                  >
                    {submitting ? "Saving..." : "Save"}
                  </GradientButton>
                </Box>
              </Grid>
            </Grid>
          </Box>
        </StyledCard>
      </Grid>
    </Grid>
  );
};

export default MedicalRecordForm;
