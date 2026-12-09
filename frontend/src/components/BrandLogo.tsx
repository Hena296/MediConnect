import React from "react";
import { Box, Typography } from "@mui/material";

interface BrandLogoProps {
  showTagline?: boolean;
  compact?: boolean;
}

const BrandLogo: React.FC<BrandLogoProps> = ({
  showTagline = true,
  compact = false,
}) => {
  const iconSize = compact ? 38 : 54;

  return (
    <Box sx={{ display: "inline-flex", alignItems: "center", gap: 1.5 }}>
      <Box
        component="svg"
        viewBox="0 0 64 64"
        sx={{ width: iconSize, height: iconSize, flexShrink: 0 }}
        role="img"
        aria-label="MediConnect healthcare logo"
      >
        <defs>
          <linearGradient id="mediConnectGradient" x1="0" y1="0" x2="1" y2="1">
            <stop offset="0%" stopColor="#087E8B" />
            <stop offset="100%" stopColor="#155EEF" />
          </linearGradient>
        </defs>
        <path
          d="M32 4 L54 13 V29 C54 43 45 54 32 60 C19 54 10 43 10 29 V13 Z"
          fill="url(#mediConnectGradient)"
        />
        <path
          d="M27 17 H37 V27 H47 V37 H37 V47 H27 V37 H17 V27 H27 Z"
          fill="#FFFFFF"
        />
        <circle cx="49" cy="14" r="5" fill="#73E0C1" />
        <circle cx="15" cy="48" r="4" fill="#73E0C1" />
      </Box>

      <Box sx={{ minWidth: 0 }}>
        <Typography
          sx={{
            fontSize: compact ? "1.2rem" : "1.65rem",
            lineHeight: 1.15,
            fontWeight: 800,
            letterSpacing: "-0.7px",
            color: "#123B50",
            whiteSpace: "nowrap",
          }}
        >
          Medi<Typography
            component="span"
            sx={{ fontSize: "inherit", fontWeight: 800, color: "#087E8B" }}
          >
            Connect
          </Typography>
        </Typography>
        {showTagline && (
          <Typography
            sx={{
              mt: 0.4,
              fontSize: compact ? "0.65rem" : "0.78rem",
              fontWeight: 600,
              color: "#647987",
              letterSpacing: "0.1px",
            }}
          >
            Modern healthcare. Built on trust. Connected by care.
          </Typography>
        )}
      </Box>
    </Box>
  );
};

export default BrandLogo;
