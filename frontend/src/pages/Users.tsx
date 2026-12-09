
import React, { useEffect, useState } from "react";
import {
  Grid,
  IconButton,
  CircularProgress,
  Alert,
  Chip,
  Checkbox,
  FormControlLabel,
  Tooltip,
  Dialog,
  DialogTitle,
  DialogContent,
  DialogActions,
  TextField,
  MenuItem,
} from "@mui/material";
import {
  Add as AddIcon,
  Refresh as RefreshIcon,
  Edit as EditIcon,
  Delete as DeleteIcon,
} from "@mui/icons-material";
import { motion } from "framer-motion";
import { useUsers } from "../hooks/useUsers";
import { User } from "../types";
import { userApi } from "../services/api";
import { useSelector } from "react-redux";
import { RootState } from "../store";
import {
  StyledCard,
  StyledTableContainer,
  StyledTable,
  StyledTableHead,
  StyledTableRow,
  StyledTableCell,
  StyledTableBody,
  GradientTypography,
  StyledButton,
  StyledAvatar,
} from "../styles/shared";
import UserRoleFilter from "../components/UserRoleFilter";
import ExportUsersButton from "../components/ExportUsersButton";

const Users: React.FC = () => {
  const { users, loading, error, getUsers, removeUser } = useUsers();

  type UserForm = {
    firstName: string;
    lastName: string;
    email: string;
    password: string;
    role: User["role"];
    phoneNumber: string;
    address: string;
    specialization: string;
  };

  const emptyForm: UserForm = {
    firstName: "",
    lastName: "",
    email: "",
    password: "",
    role: "ROLE_PATIENT",
    phoneNumber: "",
    address: "",
    specialization: "",
  };

  const [dialogOpen, setDialogOpen] = useState(false);
  const [editingUserId, setEditingUserId] = useState<number | null>(null);
  const [formData, setFormData] = useState<UserForm>(emptyForm);
  const [formError, setFormError] = useState("");

  const [selectedRoles, setSelectedRoles] = useState<string[]>([]);
  const [selectedUsers, setSelectedUsers] = useState<number[]>([]);
  const [selectAll, setSelectAll] = useState(false);

  const { user } = useSelector((state: RootState) => state.auth);

  useEffect(() => {
    getUsers();
  }, [getUsers]);

  const filteredUsers =
    selectedRoles.length > 0
      ? users.filter((user) => selectedRoles.includes(user.role))
      : users;

  const handleRoleFilterChange = (roles: string[]) => {
    setSelectedRoles(roles);
    setSelectedUsers([]);
    setSelectAll(false);
  };

  const handleUserSelect = (userId: number) => {
    setSelectedUsers((prev) =>
      prev.includes(userId)
        ? prev.filter((id) => id !== userId)
        : [...prev, userId]
    );
  };

  const handleSelectAll = () => {
    if (selectAll) {
      setSelectedUsers([]);
    } else {
      setSelectedUsers(filteredUsers.map((user) => user.id));
    }

    setSelectAll(!selectAll);
  };

  useEffect(() => {
    if (
      filteredUsers.length > 0 &&
      selectedUsers.length === filteredUsers.length
    ) {
      setSelectAll(true);
    } else {
      setSelectAll(false);
    }
  }, [selectedUsers, filteredUsers]);

  if (!user || user.role !== "ROLE_ADMIN") {
    return <Alert severity="error">Administrator access is required.</Alert>;
  }

  const handleEdit = (id: number) => {
    const selected = id === 0 ? undefined : users.find((item) => item.id === id);
    setEditingUserId(selected?.id ?? null);
    setFormData(selected ? {
      firstName: selected.firstName,
      lastName: selected.lastName,
      email: selected.email,
      password: "",
      role: selected.role,
      phoneNumber: selected.phoneNumber ?? "",
      address: selected.address ?? "",
      specialization: selected.specialization ?? "",
    } : emptyForm);
    setFormError("");
    setDialogOpen(true);
  };

  const handleSaveUser = async () => {
    if (!formData.firstName.trim() || !formData.lastName.trim() || !formData.email.trim()) {
      setFormError("First name, last name, and email are required.");
      return;
    }
    if (formData.firstName.trim().length > 80 || formData.lastName.trim().length > 80) {
      setFormError("First and last names must not exceed 80 characters.");
      return;
    }
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(formData.email.trim())) {
      setFormError("Enter a valid email address.");
      return;
    }
    if (formData.role === "ROLE_DOCTOR" && !formData.specialization.trim()) {
      setFormError("Enter a specialization for doctor accounts.");
      return;
    }
    if (!editingUserId && formData.password.length < 8) {
      setFormError("New users must have a password with at least 8 characters.");
      return;
    }
    if (formData.password && (formData.password.length < 8 || formData.password.length > 72)) {
      setFormError("Password must contain between 8 and 72 characters.");
      return;
    }

    const payload = {
      firstName: formData.firstName.trim(),
      lastName: formData.lastName.trim(),
      email: formData.email.trim(),
      role: formData.role,
      phoneNumber: formData.phoneNumber.trim(),
      address: formData.address.trim(),
      specialization: formData.role === "ROLE_DOCTOR" ? formData.specialization.trim() : "",
      ...(formData.password ? { password: formData.password } : {}),
    };

    try {
      if (editingUserId) {
        await userApi.update(editingUserId, payload);
      } else {
        await userApi.create({ ...payload, password: formData.password });
      }
      await getUsers();
      setDialogOpen(false);
      setFormData(emptyForm);
      setFormError("");
    } catch (saveError: any) {
      setFormError(
        saveError?.response?.data?.message ||
        saveError?.response?.data?.error ||
        saveError?.message ||
        "Unable to save this user."
      );
    }
  };

  const handleDelete = async (id: number) => {
    if (user?.id === id) {
      window.alert("You cannot delete the administrator account you are currently using.");
      return;
    }
    if (window.confirm("Are you sure you want to delete this user?")) {
      await removeUser(id);

      if (selectedUsers.includes(id)) {
        setSelectedUsers((prev) =>
          prev.filter((userId) => userId !== id)
        );
      }
    }
  };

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
      <Alert severity="error" sx={{ mb: 2 }}>
        {error}
      </Alert>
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
          <GradientTypography variant="h4" gutterBottom>
            Users
          </GradientTypography>
        </Grid>

        <Grid item xs={12}>
          <StyledCard>
            <Grid container spacing={2} alignItems="center" sx={{ mb: 2 }}>
              <Grid item>
                <StyledButton
                  variant="contained"
                  startIcon={<RefreshIcon />}
                  onClick={() => getUsers()}
                >
                  Refresh
                </StyledButton>
              </Grid>

              <Grid item>
                <StyledButton
                  variant="contained"
                  startIcon={<AddIcon />}
                  onClick={() => handleEdit(0)}
                >
                  Add User
                </StyledButton>
              </Grid>

              <Grid item>
                <UserRoleFilter
                  selectedRoles={selectedRoles}
                  onChange={handleRoleFilterChange}
                />
              </Grid>

              <Grid item>
                <ExportUsersButton
                  users={filteredUsers}
                  selectedUsers={
                    selectedUsers.length > 0 ? selectedUsers : undefined
                  }
                />
              </Grid>
            </Grid>

            <Grid container spacing={2} alignItems="center" sx={{ mb: 2 }}>
              <Grid item>
                <FormControlLabel
                  control={
                    <Checkbox
                      checked={selectAll}
                      onChange={handleSelectAll}
                      color="primary"
                    />
                  }
                  label={`Select All (${filteredUsers.length})`}
                />
              </Grid>

              {selectedUsers.length > 0 && (
                <Grid item>
                  <Chip
                    label={`${selectedUsers.length} users selected`}
                    color="primary"
                    variant="outlined"
                  />
                </Grid>
              )}
            </Grid>

            <StyledTableContainer>
              <StyledTable>
                <StyledTableHead>
                  <StyledTableRow>
                    <StyledTableCell padding="checkbox">
                      <Checkbox
                        checked={selectAll}
                        onChange={handleSelectAll}
                        color="primary"
                      />
                    </StyledTableCell>

                    <StyledTableCell>User</StyledTableCell>
                    <StyledTableCell>Email</StyledTableCell>
                    <StyledTableCell>Role</StyledTableCell>
                    <StyledTableCell>Created At</StyledTableCell>
                    <StyledTableCell align="right">
                      Actions
                    </StyledTableCell>
                  </StyledTableRow>
                </StyledTableHead>

                <StyledTableBody>
                  {filteredUsers.length === 0 ? (
                    <StyledTableRow>
                      <StyledTableCell colSpan={6} align="center">
                        {selectedRoles.length > 0
                          ? `No users found with the selected role(s): ${selectedRoles.join(
                              ", "
                            )}`
                          : "No users found"}
                      </StyledTableCell>
                    </StyledTableRow>
                  ) : (
                    filteredUsers.map((user: User) => (
                      <StyledTableRow
                        key={user.id}
                        selected={selectedUsers.includes(user.id)}
                        hover
                      >
                        <StyledTableCell padding="checkbox">
                          <Checkbox
                            checked={selectedUsers.includes(user.id)}
                            onChange={() => handleUserSelect(user.id)}
                            color="primary"
                          />
                        </StyledTableCell>

                        <StyledTableCell>
                          <Grid container spacing={1} alignItems="center">
                            <Grid item>
                              <StyledAvatar>
                                {user.firstName[0]}
                                {user.lastName[0]}
                              </StyledAvatar>
                            </Grid>

                            <Grid item>
                              {user.firstName} {user.lastName}
                            </Grid>
                          </Grid>
                        </StyledTableCell>

                        <StyledTableCell>
                          {user.email}
                        </StyledTableCell>

                        <StyledTableCell>
                          <Chip
                            label={user.role.replace("ROLE_", "")}
                            color={
                              user.role === "ROLE_ADMIN"
                                ? "primary"
                                : user.role === "ROLE_DOCTOR"
                                ? "success"
                                : "default"
                            }
                            size="small"
                          />
                        </StyledTableCell>

                        <StyledTableCell>
                          {new Date(user.createdAt).toLocaleDateString()}
                        </StyledTableCell>

                        <StyledTableCell align="right">
                          <Tooltip title="Edit User">
                            <IconButton
                              size="small"
                              onClick={() => handleEdit(user.id)}
                              sx={{ mr: 1 }}
                            >
                              <EditIcon />
                            </IconButton>
                          </Tooltip>

                          <Tooltip title="Delete User">
                            <IconButton
                              size="small"
                              onClick={() => handleDelete(user.id)}
                              color="error"
                            >
                              <DeleteIcon />
                            </IconButton>
                          </Tooltip>
                        </StyledTableCell>
                      </StyledTableRow>
                    ))
                  )}
                </StyledTableBody>
              </StyledTable>
            </StyledTableContainer>
          </StyledCard>
        </Grid>
      </Grid>

      <Dialog open={dialogOpen} onClose={() => setDialogOpen(false)} fullWidth maxWidth="sm">
        <DialogTitle>{editingUserId ? "Edit User" : "Create User"}</DialogTitle>
        <DialogContent>
          {formError && <Alert severity="error" sx={{ mb: 2 }}>{formError}</Alert>}
          <Grid container spacing={2} sx={{ mt: 0 }}>
            <Grid item xs={12} sm={6}>
              <TextField fullWidth label="First Name" value={formData.firstName}
                onChange={(event) => setFormData({ ...formData, firstName: event.target.value })} />
            </Grid>
            <Grid item xs={12} sm={6}>
              <TextField fullWidth label="Last Name" value={formData.lastName}
                onChange={(event) => setFormData({ ...formData, lastName: event.target.value })} />
            </Grid>
            <Grid item xs={12}>
              <TextField fullWidth type="email" label="Email" value={formData.email}
                onChange={(event) => setFormData({ ...formData, email: event.target.value })} />
            </Grid>
            <Grid item xs={12}>
              <TextField fullWidth select label="Role" value={formData.role}
                disabled={editingUserId === user?.id}
                onChange={(event) => setFormData({ ...formData, role: event.target.value as User["role"] })}>
                <MenuItem value="ROLE_PATIENT">Patient</MenuItem>
                <MenuItem value="ROLE_DOCTOR">Doctor</MenuItem>
                <MenuItem value="ROLE_ADMIN">Administrator</MenuItem>
              </TextField>
            </Grid>
            {formData.role === "ROLE_DOCTOR" && (
              <Grid item xs={12}>
                <TextField fullWidth label="Specialization" value={formData.specialization}
                  onChange={(event) => setFormData({ ...formData, specialization: event.target.value })} />
              </Grid>
            )}
            <Grid item xs={12}>
              <TextField fullWidth label="Phone Number" value={formData.phoneNumber}
                onChange={(event) => setFormData({ ...formData, phoneNumber: event.target.value })} />
            </Grid>
            <Grid item xs={12}>
              <TextField fullWidth label="Address" multiline minRows={2} value={formData.address}
                onChange={(event) => setFormData({ ...formData, address: event.target.value })} />
            </Grid>
            <Grid item xs={12}>
              <TextField fullWidth type="password"
                label={editingUserId ? "New Password (leave blank to keep current)" : "Temporary Password"}
                value={formData.password}
                onChange={(event) => setFormData({ ...formData, password: event.target.value })} />
            </Grid>
          </Grid>
        </DialogContent>
        <DialogActions>
          <StyledButton onClick={() => setDialogOpen(false)}>Cancel</StyledButton>
          <StyledButton variant="contained" onClick={handleSaveUser}>
            {editingUserId ? "Save Changes" : "Create User"}
          </StyledButton>
        </DialogActions>
      </Dialog>
    </motion.div>
  );
};

export default Users;
