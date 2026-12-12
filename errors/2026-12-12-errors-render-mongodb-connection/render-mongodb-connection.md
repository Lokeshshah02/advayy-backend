# Render runtime error: MongoDB connection refused

- Date: 2026-12-12
- Project: `advayy-backend`
- Context: Hosted API request to `/api/categories`

## Error description

The deployed service returned HTTP 400 for `GET /api/categories`. Its response reported a MongoDB socket connection refusal to `localhost:27017`.

## Root cause

The deployed application is resolving the MongoDB URI to its local development address. In Render, `localhost` refers to the application container, not the MongoDB Atlas cluster.

## Fix attempts

### Attempt error fix 1

- Confirmed the API process responds, but the categories request cannot connect to MongoDB.
- Confirmed both `master` and `feature/backend-docker-deployment` contain the corrected backend build commit.
- Required deployment action: set `SPRING_DATA_MONGODB_URI` in the Render service Environment settings to the Atlas connection string for the `advayy` database, verify the Atlas database user's credentials and network access list, then redeploy.
- No credentials or connection strings are recorded here. The Render dashboard setting could not be inspected or changed from this workspace.
- Validation pending: retry `GET /api/categories` after the Render environment variable is set; expect a successful response rather than a localhost connection error.
