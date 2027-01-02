# Infrastructure readiness

## Current components

The Python backend exposes the application API and stores local data in SQLite.
The model router uses an optional Ollama instance. Configure
`GOPALUH_OLLAMA_URL`, `GOPALUH_MODEL` and, optionally,
`GOPALUH_FALLBACK_MODEL` to select installed local models.

## Future deployment

An owner-operated deployment can run the API and Ollama on separate machines.
An API gateway can sit in front of the backend when a deployment requires
multiple instances or routing. Choose capacity and hosting with the owner
before provisioning anything.

SQLite remains the current database. For a shared deployment, evaluate
PostgreSQL and implement and test a storage adapter and data migration before
switching existing installations. PostgreSQL support is not implemented here.

## Operational preparation

- Record the database location and the installed model names for each deployment.
- Plan periodic SQLite backups using SQLite's backup facility. Test restoration
  into a separate database and verify representative conversations and settings.
- Track API availability, model response time, failed requests and disk usage.
  Select monitoring and retention settings with the deployment owner.
- Test model unavailability and fallback with locally installed models before
  relying on the fallback in a deployment.

No hosting, subscription, database service or paid inference was provisioned.
These deployment steps remain owner-operated work.
