
import React from "react";
import {
  Paper,
  Typography,
  Chip,
  Box,
  useTheme,
  Stack,
  Divider
} from "@mui/material";
import {
  MedicalServices,
  Science,
  Medication,
  Event
} from "@mui/icons-material";
import type { MedicalRecord, LabReport, Prescription } from "../types";

interface TimelineEvent {
  id: number;
  type: "medical-record" | "lab-report" | "prescription";
  date: string;
  title: string;
  description: string;
  doctor?: string;
}

interface HealthTimelineProps {
  medicalRecords: MedicalRecord[];
  labReports: LabReport[];
  prescriptions: Prescription[];
}

const HealthTimeline: React.FC<HealthTimelineProps> = ({
  medicalRecords,
  labReports,
  prescriptions
}) => {
  const theme = useTheme();

  const events: TimelineEvent[] = [
    ...medicalRecords.map((record) => ({
      id: record.id,
      type: "medical-record" as const,
      date: record.createdAt,
      title: `Medical Visit: ${record.diagnosis}`,
      description: record.treatment,
      doctor: `${record.doctor.firstName} ${record.doctor.lastName}`
    })),

    ...labReports.map((report) => ({
      id: report.id,
      type: "lab-report" as const,
      date: report.reportDate || report.testDate,
      title: `Lab Test: ${report.testName}`,
      description: report.testResults,
      doctor: `${report.doctor.firstName} ${report.doctor.lastName}`
    })),

    ...prescriptions.map((prescription) => ({
      id: prescription.id,
      type: "prescription" as const,
      date: prescription.startDate,
      title: `Prescription: ${prescription.medicationName}`,
      description: `${prescription.dosage} - ${prescription.instructions}. Valid until ${prescription.endDate}`,
      doctor: prescription.doctorName
    }))
  ].sort(
    (a, b) => new Date(b.date).getTime() - new Date(a.date).getTime()
  );

  const getIcon = (type: TimelineEvent["type"]) => {
    switch (type) {
      case "medical-record":
        return <MedicalServices />;
      case "lab-report":
        return <Science />;
      case "prescription":
        return <Medication />;
      default:
        return <Event />;
    }
  };

  const getColor = (type: TimelineEvent["type"]) => {
    switch (type) {
      case "medical-record":
        return theme.palette.primary.main;
      case "lab-report":
        return theme.palette.info.main;
      case "prescription":
        return theme.palette.success.main;
      default:
        return theme.palette.secondary.main;
    }
  };

  if (events.length === 0) {
    return (
      <Paper sx={{ p: 3, textAlign: "center" }}>
        <Typography color="text.secondary">
          No health history available yet.
        </Typography>
      </Paper>
    );
  }

  return (
    <Stack spacing={2}>
      {events.map((event, index) => (
        <Box key={`${event.type}-${event.id}`}>
          <Box sx={{ display: "flex", gap: 2, alignItems: "flex-start" }}>
            <Box
              sx={{
                color: "#fff",
                bgcolor: getColor(event.type),
                borderRadius: "50%",
                width: 40,
                height: 40,
                display: "flex",
                alignItems: "center",
                justifyContent: "center",
                flexShrink: 0
              }}
            >
              {getIcon(event.type)}
            </Box>

            <Paper elevation={2} sx={{ p: 2, flex: 1 }}>
              <Typography variant="caption" color="text.secondary">
                {event.date
                  ? new Date(event.date).toLocaleDateString()
                  : "Date unavailable"}
              </Typography>

              <Typography variant="h6">
                {event.title}
              </Typography>

              <Typography variant="body2" color="text.secondary">
                {event.description}
              </Typography>

              {event.doctor && (
                <Chip
                  label={`Dr. ${event.doctor}`}
                  size="small"
                  color="primary"
                  variant="outlined"
                  sx={{ mt: 1 }}
                />
              )}
            </Paper>
          </Box>

          {index < events.length - 1 && (
            <Divider sx={{ ml: 2.5, my: 1 }} />
          )}
        </Box>
      ))}
    </Stack>
  );
};

export default HealthTimeline;
