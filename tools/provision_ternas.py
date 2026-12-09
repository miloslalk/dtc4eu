#!/usr/bin/env python3
"""Provision a partner country's ternas on a running platform via the admin API.

Reads a JSON roster (people, facilities, ternas — see the shape below), then, in
one annual cycle: creates the user accounts with temporary passwords, the
facilities, each facility's participation naming its Internal Facilitator, and
the ternas with their coordinators and dates. Safe to re-run: existing users
(by username), facilities (by code) and ternas (by code in the cycle) are
reused, not changed — but only when they are the same person (email) or
facility (name), otherwise the run stops. A facility's participation is only
written while it names no Internal Facilitator (its checklist kept); one naming
somebody else stops the run rather than undo an admin's change.

Rosters hold real names and emails, so keep them in tools/private/ (git-ignored).
The new accounts' temporary passwords are written next to the roster as
<roster>.credentials.csv (mode 600); they must be changed at first login and
expire if unused (14 days by default, V20) — an admin then sets a new one.

  PLATFORM_URL=https://platform.dtc4.eu python3 tools/provision_ternas.py \\
      tools/private/turkey_ternas.json --cycle 2026-2027 [--dry-run]

Roster shape:
  {"country": "Türkiye", "preferredLang": "tr",
   "people":     [{"username", "fullName", "email", "roles": [...]}],
   "facilities": [{"code", "name", "provider", "city", "facilitator": <username>}],
   "ternas":     [{"code", "type", "facilities": [<code> x3], "coordinators": [<username>],
                   "foundingMeetingDate", "visitDates": [...], "finalForumDate"}]}
Facility setting/subtype default to TC / DAY_TC (Day Therapeutic Communities).
"""
import argparse
import csv
import getpass
import json
import os
import secrets
import string
import sys
import urllib.error
import urllib.parse
import urllib.request


class NoRedirect(urllib.request.HTTPRedirectHandler):
    """A redirect would replay the bearer token (and turn POSTs into GETs): refuse it."""

    def redirect_request(self, req, fp, code, msg, headers, newurl):
        raise urllib.error.HTTPError(req.full_url, code, f"refused redirect to {newurl}", headers, fp)


class Api:
    def __init__(self, base):
        url = urllib.parse.urlsplit(base)
        if url.scheme != "https" and not (url.scheme == "http"
                                          and url.hostname in ("localhost", "127.0.0.1")):
            sys.exit("PLATFORM_URL must be https:// (plain http only for localhost): "
                     "the admin password is sent with the first request")
        self.base = base.rstrip("/") + "/api/v1"
        self.opener = urllib.request.build_opener(NoRedirect)
        self.token = None
        self.cycle_id = None

    def call(self, method, path, body=None):
        headers = {"Content-Type": "application/json"}
        if self.token:
            headers["Authorization"] = "Bearer " + self.token
        if self.cycle_id:
            headers["X-Cycle-Id"] = str(self.cycle_id)
        data = json.dumps(body).encode() if body is not None else None
        request = urllib.request.Request(self.base + path, data=data, method=method, headers=headers)
        try:
            with self.opener.open(request) as response:
                raw = response.read()
                return response.status, json.loads(raw) if raw else None
        except urllib.error.HTTPError as error:
            raw = error.read()
            try:
                payload = json.loads(raw)
            except ValueError:
                payload = {"message": raw.decode(errors="replace")}
            return error.code, payload

    def find(self, path, params, match):
        status, page = self.call("GET", path + "?" + urllib.parse.urlencode({**params, "size": 100}))
        if status != 200:
            sys.exit(f"GET {path} failed (HTTP {status}): {page}")
        return next((row for row in page["content"] if match(row)), None)


def temporary_password():
    alphabet = string.ascii_letters + string.digits
    core = "".join(secrets.choice(alphabet) for _ in range(12))
    return core + secrets.choice("!#%*+-") + secrets.choice(string.digits)


def save_credentials(path, row):
    fd = os.open(path, os.O_WRONLY | os.O_CREAT | os.O_APPEND, 0o600)
    os.fchmod(fd, 0o600)  # also when an older, looser file is appended to
    with os.fdopen(fd, "a", newline="", encoding="utf-8") as handle:
        writer = csv.writer(handle)
        if handle.tell() == 0:
            writer.writerow(["fullName", "email", "username", "temporaryPassword"])
        writer.writerow(row)


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("roster")
    parser.add_argument("--cycle", required=True, help="annual cycle code, e.g. 2026-2027")
    parser.add_argument("--dry-run", action="store_true", help="validate the roster and print the plan only")
    args = parser.parse_args()

    with open(args.roster, encoding="utf-8") as handle:
        roster = json.load(handle)
    people = {p["username"]: p for p in roster["people"]}
    facilities = {f["code"]: f for f in roster["facilities"]}
    for facility in facilities.values():
        if facility["facilitator"] not in people:
            sys.exit(f"{facility['code']}: facilitator {facility['facilitator']} is not in people")
    for terna in roster["ternas"]:
        unknown = [c for c in terna["facilities"] if c not in facilities] \
            + [u for u in terna["coordinators"] if u not in people]
        if unknown:
            sys.exit(f"{terna['code']}: unknown {', '.join(unknown)}")
        if len(terna["facilities"]) != 3:
            sys.exit(f"{terna['code']}: a terna links exactly 3 facilities")

    if args.dry_run:
        for p in people.values():
            print(f"user      {p['username']:<28} {', '.join(p['roles']):<22} {p['fullName']}")
        for f in facilities.values():
            print(f"facility  {f['code']:<6} IF {f['facilitator']:<24} {f['name']}")
        for t in roster["ternas"]:
            print(f"terna     {t['code']:<6} {t['type']} {'/'.join(t['facilities'])}  "
                  f"coord {', '.join(t['coordinators'])}  visits {t.get('visitDates') or '-'}")
        return

    api = Api(os.environ.get("PLATFORM_URL") or sys.exit("set PLATFORM_URL, e.g. https://platform.dtc4.eu"))
    username = input("Admin username: ")
    status, tokens = api.call("POST", "/auth/login",
                              {"username": username, "password": getpass.getpass("Admin password: ")})
    if status != 200:
        sys.exit(f"Admin login failed (HTTP {status}).")
    api.token = tokens["accessToken"]

    status, cycles = api.call("GET", "/cycles")
    cycle = next((c for c in cycles or [] if c["code"] == args.cycle), None)
    if cycle is None:
        sys.exit(f"No cycle {args.cycle}; have {[c['code'] for c in cycles or []]}")
    api.cycle_id = cycle["id"]
    print(f"Cycle {cycle['code']} (id {cycle['id']}, {cycle['status']})")

    credentials_path = os.path.splitext(args.roster)[0] + ".credentials.csv"
    created = 0
    user_ids = {}
    for p in people.values():
        password = temporary_password()
        status, body = api.call("POST", "/users", {
            "username": p["username"], "email": p.get("email") or None, "fullName": p["fullName"],
            "preferredLang": p.get("preferredLang", roster.get("preferredLang", "en")),
            "password": password, "roles": p["roles"], "mustChangePassword": True})
        if status == 201:
            user_ids[p["username"]] = body["id"]
            # saved at once: an account whose password is lost to a later failure needs a manual reset
            save_credentials(credentials_path, (p["fullName"], p.get("email", ""), p["username"], password))
            created += 1
            print(f"user      {p['username']:<28} created")
        elif status == 409:
            existing = api.find("/users", {"q": p["username"]}, lambda u: u["username"] == p["username"])
            if existing is None:
                sys.exit(f"user {p['username']}: {body.get('message')} (email held by another account?)")
            if not p.get("email") or (existing.get("email") or "").lower() != p["email"].lower():
                # reusing someone else's account would hand them this roster's facility/terna scope
                sys.exit(f"user {p['username']} already exists with a different email ({existing.get('email')}) "
                         "— a different person? Pick another username in the roster.")
            missing = set(p["roles"]) - set(existing["roles"])
            if missing:
                print(f"user      {p['username']:<28} EXISTS without role(s) {', '.join(sorted(missing))} — "
                      "add them in the admin UI, then re-run")
            else:
                print(f"user      {p['username']:<28} exists (reused)")
            user_ids[p["username"]] = existing["id"]
        else:
            sys.exit(f"user {p['username']} failed (HTTP {status}): {body}")

    if created:
        print(f"Temporary passwords for {created} new account(s): {credentials_path}\n"
              "Send each password apart from its username, then delete the file (it syncs to iCloud).")

    facility_ids = {}
    for f in facilities.values():
        status, body = api.call("POST", "/facilities", {
            "facilityCode": f["code"], "facilityType": f.get("type", "TC"),
            "facilitySubtype": f.get("subtype", "DAY_TC"), "name": f["name"], "provider": f.get("provider"),
            "country": f.get("country", roster.get("country")), "city": f.get("city")})
        if status == 201:
            print(f"facility  {f['code']:<6} created")
        elif status == 409:
            body = api.find("/facilities", {"q": f["code"]}, lambda row: row["facilityCode"] == f["code"])
            if body is None or body["name"].strip() != f["name"].strip():
                # codes are unique across countries: never re-staff another partner's facility
                sys.exit(f"facility {f['code']} already exists as {body['name'] if body else 'an unlisted facility'!r}"
                         " — a code clash? Pick another code in the roster.")
            print(f"facility  {f['code']:<6} exists (reused)")
        else:
            sys.exit(f"facility {f['code']} failed (HTTP {status}): {body}")
        facility_ids[f["code"]] = body["id"]

        facilitator_id = user_ids[f["facilitator"]]
        path = f"/facilities/{facility_ids[f['code']]}/participation"
        status, current = api.call("GET", path)
        if status == 200 and current.get("internalFacilitatorId") == facilitator_id:
            print(f"facility  {f['code']:<6} Internal Facilitator {f['facilitator']} (already set)")
            continue
        if status == 200 and current.get("internalFacilitatorId") is not None:
            sys.exit(f"facility {f['code']}: Internal Facilitator is {current.get('internalFacilitatorName')} "
                     f"in this cycle, not {f['facilitator']} — change it in the admin UI if the roster is right")
        if status not in (200, 404):
            sys.exit(f"participation {f['code']} failed (HTTP {status}): {current.get('message')}")
        # POST replaces the whole record: carry over the activity and checklist already recorded
        kept = {k: current.get(k) for k in ("activity", "sagDone", "qcncDone", "dtcroLongFormDone",
                                            "foundationMeetingDone", "finalForumDone")} if status == 200 else {}
        status, body = api.call("POST", path, {**kept, "activity": kept.get("activity") or "VISITING_TERNA",
                                               "internalFacilitatorId": facilitator_id})
        if status not in (200, 201):
            sys.exit(f"participation {f['code']} failed (HTTP {status}): {body.get('message')}")
        print(f"facility  {f['code']:<6} Internal Facilitator {f['facilitator']}")

    for t in roster["ternas"]:
        visits = [{"visitOrder": i + 1, "visitDate": d} for i, d in enumerate(t.get("visitDates") or [])]
        status, body = api.call("POST", "/ternas", {
            "ternaCode": t["code"], "ternaType": t["type"],
            "facilityIds": [facility_ids[c] for c in t["facilities"]],
            "coordinatorIds": [user_ids[u] for u in t["coordinators"]],
            "foundingMeetingDate": t.get("foundingMeetingDate"), "finalForumDate": t.get("finalForumDate"),
            "visitDates": visits})
        if status == 201:
            print(f"terna     {t['code']:<6} created")
        elif status == 409 and "already exists" in body.get("message", ""):
            print(f"terna     {t['code']:<6} exists (left as is)")
        else:
            sys.exit(f"terna {t['code']} failed (HTTP {status}): {body.get('message')}")


if __name__ == "__main__":
    main()
