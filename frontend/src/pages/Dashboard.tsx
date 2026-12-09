
import React, { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import {
  Box,
  Grid,
  CardContent,
  List,
  ListItem,
  ListItemButton,
  ListItemText,
  ListItemIcon,
  CircularProgress,
  CardHeader,
  Typography,
} from "@mui/material";
import {
  MedicalServices,
  Science,
  LocalPharmacy,
  Person,
  People,
  AdminPanelSettings,
} from "@mui/icons-material";
import { useAppSelector } from "../store";
import { useMedicalRecords } from "../hooks/useMedicalRecords";
import { useLabReports } from "../hooks/useLabReports";
import { usePrescriptions } from "../hooks/usePrescriptions";
import {
  StyledCard,
  GradientTypography,
} from "../styles/shared";

const Dashboard: React.FC = () => {
  const { user } = useAppSelector((state) => state.auth);

  console.log("Logged-in user:", user);
  console.log("Logged-in role:", user?.role);
  
  const navigate = useNavigate();
  const [loading, setLoading] = useState(true);

  const { records: medicalRecords, getAllRecords: getMedicalRecords } =
    useMedicalRecords();

  const { reports: labReports, getAllReports: getLabReports } =
    useLabReports();

  const {
    prescriptions,
    getAllPrescriptions: getPrescriptions,
  } = usePrescriptions();

  useEffect(() => {
    const fetchData = async () => {
      setLoading(true);

      try {
        await Promise.all([
          getMedicalRecords(),
          getLabReports(),
          getPrescriptions(),
        ]);
      } catch (error) {
        console.error("Failed to load dashboard data:", error);
      } finally {
        setLoading(false);
      }
    };

    fetchData();
  }, [
  user?.role,
  getMedicalRecords,
  getLabReports,
  getPrescriptions,
]);
  const getSummaryCards = () => [
    {
      title: "Medical Records",
      value: medicalRecords.length,
      icon: <MedicalServices sx={{ fontSize: 40 }} />,
    },
    {
      title: "Lab Reports",
      value: labReports.length,
      icon: <Science sx={{ fontSize: 40 }} />,
    },
    {
      title: "Prescriptions",
      value: prescriptions.length,
      icon: <LocalPharmacy sx={{ fontSize: 40 }} />,
    },
  ];

  const getQuickActions = () => {
    if (user?.role === "ROLE_ADMIN") {
      return [
        {
          text: "View Medical Records",
          icon: <MedicalServices />,
          path: "/medical-records",
        },
        {
          text: "View Lab Reports",
          icon: <Science />,
          path: "/lab-reports",
        },
        {
          text: "View Prescriptions",
          icon: <LocalPharmacy />,
          path: "/prescriptions",
        },
      ];
    }

    if (user?.role === "ROLE_DOCTOR") {
      return [
        {
          text: "Add Medical Record",
          icon: <MedicalServices />,
          path: "/medical-records/new",
        },
        {
          text: "Add Lab Report",
          icon: <Science />,
          path: "/lab-reports/new",
        },
        {
          text: "Add Prescription",
          icon: <LocalPharmacy />,
          path: "/prescriptions/new",
        },
      ];
    }

    return [
      {
        text: "View Medical Records",
        icon: <MedicalServices />,
        path: "/medical-records",
      },
      {
        text: "View Lab Reports",
        icon: <Science />,
        path: "/lab-reports",
      },
      {
        text: "View Prescriptions",
        icon: <LocalPharmacy />,
        path: "/prescriptions",
      },
      {
        text: "Update Profile",
        icon: <Person />,
        path: "/profile",
      },
    ];
  };

  const getRecentActivities = () => {
    if (user?.role === "ROLE_ADMIN") {
      return [
        {
          type: "User Management",
          description: "Manage registered users",
          date: new Date().toISOString(),
          icon: <People />,
        },
        {
          type: "System",
          description: "System administration",
          date: new Date().toISOString(),
          icon: <AdminPanelSettings />,
        },
      ];
    }

    const activities = [
      ...medicalRecords.map((record) => ({
        type: "Medical Record",
        description: record.diagnosis,
        date: record.createdAt,
        icon: <MedicalServices />,
      })),

      ...labReports.map((report) => ({
        type: "Lab Report",
        description: report.testName,
        date: report.reportDate || report.testDate,
        icon: <Science />,
      })),

      ...prescriptions.map((prescription) => ({
        type: "Prescription",
        description: prescription.medicationName,
        date: prescription.startDate,
        icon: <LocalPharmacy />,
      })),
    ];

    return activities
      .sort(
        (a, b) =>
          new Date(b.date).getTime() - new Date(a.date).getTime()
      )
      .slice(0, 5);
  };

  if (loading) {
    return (
      <Box
        sx={{
          display: "flex",
          justifyContent: "center",
          alignItems: "center",
          height: "100vh",
        }}
      >
        <CircularProgress />
      </Box>
    );
  }

  return (
    <Box sx={{ p: 3 }}>
      <GradientTypography variant="h4" gutterBottom>
        Welcome back, {user?.firstName}!
      </GradientTypography>

      <Grid container spacing={3}>
        {getSummaryCards().map((card) => (
          <Grid item xs={12} sm={6} md={3} key={card.title}>
            <StyledCard>
              <CardContent sx={{ textAlign: "center", p: 3 }}>
                <Box
                  sx={{
                    width: 60,
                    height: 60,
                    borderRadius: "50%",
                    display: "flex",
                    alignItems: "center",
                    justifyContent: "center",
                    margin: "0 auto",
                    mb: 2,
                    background: "linear-gradient(45deg, #667eea, #764ba2)",
                    color: "white",
                    boxShadow: "0 4px 20px rgba(102, 126, 234, 0.3)",
                  }}
                >
                  {card.icon}
                </Box>

                <Typography
                  variant="h3"
                  sx={{
                    fontWeight: 700,
                    background: "linear-gradient(45deg, #667eea, #764ba2)",
                    backgroundClip: "text",
                    WebkitBackgroundClip: "text",
                    WebkitTextFillColor: "transparent",
                  }}
                >
                  {card.value}
                </Typography>

                <Typography
                  variant="body1"
                  color="text.secondary"
                  sx={{ mt: 1 }}
                >
                  {card.title}
                </Typography>
              </CardContent>
            </StyledCard>
          </Grid>
        ))}

        <Grid item xs={12} md={6}>
          <StyledCard>
            <CardHeader
              title={
                <GradientTypography variant="h6">
                  Quick Actions
                </GradientTypography>
              }
            />

            <CardContent>
              <List>
                {getQuickActions().map((action) => (
                  <ListItem key={action.text} disablePadding>
                    <ListItemButton
                      onClick={() => navigate(action.path)}
                      sx={{
                        borderRadius: "12px",
                        mb: 1,
                        "&:hover": {
                          background: "rgba(0, 0, 0, 0.04)",
                        },
                      }}
                    >
                      <ListItemIcon sx={{ color: "primary.main" }}>
                        {action.icon}
                      </ListItemIcon>

                      <ListItemText primary={action.text} />
                    </ListItemButton>
                  </ListItem>
                ))}
              </List>
            </CardContent>
          </StyledCard>
        </Grid>

        <Grid item xs={12} md={6}>
          <StyledCard>
            <CardHeader
              title={
                <GradientTypography variant="h6">
                  Recent Activities
                </GradientTypography>
              }
            />

            <CardContent>
              <List>
                {getRecentActivities().map((activity, index) => (
                  <ListItem
                    key={`${activity.type}-${index}`}
                    sx={{
                      borderRadius: "12px",
                      mb: 1,
                      "&:hover": {
                        background: "rgba(0, 0, 0, 0.04)",
                      },
                    }}
                  >
                    <ListItemIcon sx={{ color: "primary.main" }}>
                      {activity.icon}
                    </ListItemIcon>

                    <ListItemText
                      primary={activity.type}
                      secondary={
                        <>
                          {activity.description}
                          <Typography
                            component="span"
                            variant="body2"
                            color="text.secondary"
                            sx={{ display: "block" }}
                          >
                            {activity.date
                              ? new Date(activity.date).toLocaleDateString()
                              : "Date unavailable"}
                          </Typography>
                        </>
                      }
                    />
                  </ListItem>
                ))}
              </List>
            </CardContent>
          </StyledCard>
        </Grid>
      </Grid>
    </Box>
  );
};

export default Dashboard;
