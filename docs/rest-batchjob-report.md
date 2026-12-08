# REST API changes: batch jobs and reports (O3-6331)

This document describes the changes to the `batchjob`, `batchjobowner`, `report` and `batchjobartifact` endpoints. It is for frontend developers.

Base URL: `/openmrs/ws/rest/v1/stockmanagement`

## Summary of changes

1. These endpoints now return standard OpenMRS representations: `ref`, `default`, `full` and `custom:(...)`.
2. Related objects are nested objects instead of flat fields.
3. `startIndex` is now a row offset, as in other OpenMRS REST resources.
4. Errors use the standard REST error format and status codes.

## Paging

`startIndex` is the number of rows to skip. It used to be treated as a page number.

| Request | Meaning |
|---|---|
| `?limit=10&startIndex=0` | rows 1 to 10 |
| `?limit=10&startIndex=10` | rows 11 to 20 |
| `?limit=2&startIndex=1` | rows 2 and 3 |

The `report` endpoint now also supports `limit` and `startIndex`. Before, it always returned every report.

If you used `startIndex=1` to mean "page 2" before, change it to `startIndex = (page - 1) * limit`.

## Errors

Errors use the standard format: `{"error": {"message": "...", "code": "..."}}`.

| Situation | Status |
|---|---|
| Unknown `status` value in `GET /batchjob?status=...` | 400 |
| Negative `startIndex` | 400 |
| Unknown batch job or report uuid | 404 |
| Report creation with invalid parameters | 400, with field errors |

## `batchjob`

### Field mapping (old to new)

| Old flat field | New location |
|---|---|
| `creatorUuid`, `creatorGivenName`, `creatorFamilyName` | `creator` (object with `uuid`, `display`, `links`) |
| `cancelledByUuid`, `cancelledByGivenName`, `cancelledByFamilyName` | `cancelledBy` (object) |
| `locationScope` (name string), `locationScopeUuid` | `locationScope` (object with `uuid`, `display`, `links`) |
| `owners[].ownerUserUuid`, `ownerGivenName`, `ownerFamilyName` | `owners[].owner` (object) |
| `owners[].batchJobUuid` | removed |

All other fields keep their name: `batchJobType`, `status`, `description`, `startTime`, `endTime`, `expiration`, `parameters`, `privilegeScope`, `executionState`, `cancelReason`, `cancelledDate`, `exitMessage`, `completedDate`, `dateCreated`, `outputArtifactSize`, `outputArtifactFileExt`, `outputArtifactViewable`, `uuid`.

New: `display` (the description, or the uuid if there is none). `voided` is returned only in `full`.

### Representations

- `ref`: `uuid`, `display`, `links`
- `default`: all fields above, plus a `full` link
- `full`: same as `default`, plus `voided`
- `custom:(...)`: any fields you choose, for example `?v=custom:(uuid,status,creator:(uuid,display))`

Note: the `batchjob` representations are defined in `BatchJobResource.getRepresentationDescription` and have not yet been checked against a running server. The `report` endpoint and the download errors were.

Note: `GET /batchjob` only returns jobs of type `Report`, as before.

### Creating a job

`POST /batchjob` is unchanged: send `batchJobType`, `description` and `parameters`.

## `report`

Properties: `uuid`, `display` (the report name), `order`, `name`, `systemName`, `parameters`.

Example (`?v=default&limit=1`), real output:

```json
{
  "results": [
    {
      "uuid": "8df8c605-6b37-11ed-93a2-806d973f13a9",
      "display": "Stock Status Report",
      "order": 1,
      "name": "Stock Status Report",
      "systemName": "STOCK_STATUS_REPORT",
      "parameters": ["Date", "StockItemCategory", "Location", "ChildLocations", "InventoryGroupBy"],
      "links": [
        { "rel": "self", "uri": ".../report/8df8c605-6b37-11ed-93a2-806d973f13a9" },
        { "rel": "full", "uri": ".../report/8df8c605-6b37-11ed-93a2-806d973f13a9?v=full" }
      ],
      "resourceVersion": "1.8"
    }
  ]
}
```

`?v=full` returns the same properties with only a `self` link. The list endpoint without `v` returns `ref` (`uuid`, `display`).

## `batchjobowner`

Read-only and only used inside `batchjob.owners`. Properties: `uuid`, `display`, `owner` (user object), `dateCreated`.

## `batchjobartifact` (download)

`GET /batchjobartifact?id=<batch job uuid>[&download=true]`

The URL, content types and file names are unchanged. Only error responses changed. They used to return HTTP 200 with plain text. They now return standard error JSON:

| Situation | Status |
|---|---|
| Not logged in | 401 |
| Logged in without the report privilege or location scope | 403 |
| Unknown batch job, or the file no longer exists | 404 |