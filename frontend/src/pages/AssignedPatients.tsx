import { useCallback, useEffect, useMemo, useState } from "react";
import {
  Alert,
  Avatar,
  Box,
  Card,
  CardContent,
  CircularProgress,
  InputAdornment,
  TextField,
  Typography,
  IconButton,
  Tooltip,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  Paper,
} from "@mui/material";
import {
  People as PeopleIcon,
  Search as SearchIcon,
  Refresh as RefreshIcon,
} from "@mui/icons-material";
import { userApi } from "../services/api";
import type { User } from "../types";
import { useSelector } from "react-redux";
import type { RootState } from "../store";

const AssignedPatients = () => {
  const { user } = useSelector((state: RootState) => state.auth);
  const [patients, setPatients] = useState<User[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [search, setSearch] = useState("");

  const loadPatients = useCallback(async () => {
    setLoading(true);
    setError("");

    try {
      const response = await userApi.getMyPatients();
      setPatients(Array.isArray(response.data) ? response.data : []);
    } catch (err: any) {
      setError(
        err?.response?.data?.message ||
          err?.response?.data?.error ||
          err?.message ||
          "Unable to load your assigned patients."
      );
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadPatients();
  }, [loadPatients]);

  const filteredPatients = useMemo(() => {
    const term = search.trim().toLowerCase();
    if (!term) return patients;

    return patients.filter((patient) =>
      `${patient.firstName} ${patient.lastName} ${patient.email} ${patient.phoneNumber ?? ""}`
        .toLowerCase()
        .includes(term)
    );
  }, [patients, search]);

  if (user?.role !== "ROLE_DOCTOR") {
    return <Alert severity="error">This page is available to doctors only.</Alert>;
  }

  return (
    <Box sx={{ maxWidth: 1200, mx: "auto" }}>
      <Box
        sx={{
          display: "flex",
          alignItems: { xs: "flex-start", sm: "center" },
          justifyContent: "space-between",
          flexDirection: { xs: "column", sm: "row" },
          gap: 2,
          mb: 3,
        }}
      >
        <Box>
          <Typography variant="h4" fontWeight={700} color="primary.main">
            Assigned Patients
          </Typography>
          <Typography color="text.secondary" sx={{ mt: 0.5 }}>
            Patients connected to you through appointments.
          </Typography>
        </Box>
        <Tooltip title="Refresh patients">
          <span>
            <IconButton
              onClick={() => void loadPatients()}
              disabled={loading}
              color="primary"
              aria-label="Refresh assigned patients"
            >
              <RefreshIcon />
            </IconButton>
          </span>
        </Tooltip>
      </Box>

      <Card sx={{ mb: 3, borderRadius: 3 }}>
        <CardContent sx={{ display: "flex", alignItems: "center", gap: 2 }}>
          <Avatar sx={{ width: 52, height: 52, bgcolor: "primary.main" }}>
            <PeopleIcon />
          </Avatar>
          <Box>
            <Typography variant="h5" fontWeight={700}>
              {loading ? "—" : patients.length}
            </Typography>
            <Typography color="text.secondary" variant="body2">
              Assigned patients
            </Typography>
          </Box>
        </CardContent>
      </Card>

      <TextField
        fullWidth
        value={search}
        onChange={(event) => setSearch(event.target.value)}
        placeholder="Search by patient name, email, or phone"
        aria-label="Search assigned patients"
        sx={{ mb: 2, bgcolor: "background.paper" }}
        InputProps={{
          startAdornment: (
            <InputAdornment position="start">
              <SearchIcon color="action" />
            </InputAdornment>
          ),
        }}
      />

      {error && (
        <Alert severity="error" sx={{ mb: 2 }}>
          {error}
        </Alert>
      )}

      {loading ? (
        <Box sx={{ display: "flex", justifyContent: "center", py: 8 }}>
          <CircularProgress />
        </Box>
      ) : (
        <TableContainer component={Paper} sx={{ borderRadius: 3 }}>
          <Table>
            <TableHead>
              <TableRow sx={{ bgcolor: "action.hover" }}>
                <TableCell><strong>Patient</strong></TableCell>
                <TableCell><strong>Email</strong></TableCell>
                <TableCell><strong>Phone</strong></TableCell>
                <TableCell><strong>Address</strong></TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {filteredPatients.map((patient) => (
                <TableRow key={patient.id} hover>
                  <TableCell>
                    <Box sx={{ display: "flex", alignItems: "center", gap: 1.5 }}>
                      <Avatar sx={{ width: 34, height: 34, bgcolor: "secondary.main" }}>
                        {patient.firstName?.[0]?.toUpperCase() ?? "P"}
                      </Avatar>
                      <Typography fontWeight={600}>
                        {patient.firstName} {patient.lastName}
                      </Typography>
                    </Box>
                  </TableCell>
                  <TableCell>{patient.email}</TableCell>
                  <TableCell>{patient.phoneNumber || "Not provided"}</TableCell>
                  <TableCell>{patient.address || "Not provided"}</TableCell>
                </TableRow>
              ))}
              {filteredPatients.length === 0 && (
                <TableRow>
                  <TableCell colSpan={4} align="center" sx={{ py: 5 }}>
                    <Typography color="text.secondary">
                      {patients.length === 0
                        ? "No patients are currently linked to your appointments."
                        : "No patients match your search."}
                    </Typography>
                  </TableCell>
                </TableRow>
              )}
            </TableBody>
          </Table>
        </TableContainer>
      )}
    </Box>
  );
};

export default AssignedPatients;
