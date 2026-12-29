"""Recette M2 par HTTP/WS. Exécuter uniquement sur une instance locale et une base de test dédiée."""

import concurrent.futures
import json
import os
import sys
import time
import uuid
from datetime import datetime, timedelta, timezone
from urllib.error import HTTPError
from urllib.parse import urlencode, urlsplit
from urllib.request import Request, urlopen

from websocket import create_connection

base = os.environ["EDUDRIVE_E2E_URL"].rstrip("/")
parsed = urlsplit(base)
if parsed.scheme != "http" or parsed.hostname != "127.0.0.1" or not parsed.port:
    raise SystemExit("Spécifier une instance de test locale via EDUDRIVE_E2E_URL.")
prefix = "/api/v1"
password = os.environ["EDUDRIVE_E2E_PASSWORD"]
failures = []


def call(method, path, token=None, body=None, expected=(200,), key=None, query=None):
    headers = {"Accept": "text/calendar" if path.endswith(".ics") else "application/json"}
    if token:
        headers["Authorization"] = "Bearer " + token
    if body is not None:
        headers["Content-Type"] = "application/json"
    if key:
        headers["Idempotency-Key"] = str(key)
    url = base + path + ("?" + urlencode(query) if query else "")
    request = Request(url, data=json.dumps(body).encode() if body is not None else None,
                      headers=headers, method=method)
    try:
        response = urlopen(request, timeout=20)
    except HTTPError as error:
        response = error
    with response:
        raw = response.read()
        mime = response.headers.get("Content-Type", "")
        data = json.loads(raw) if raw and "json" in mime else raw
        assert response.status in expected, (
            method, path, response.status, str(data)[:240]
        )
        return response.status, data


def login_session(name):
    _, session = call("POST", prefix + "/auth/login", body={
        "identifier": name + "@edudrive.demo", "password": password,
    })
    return session


def login(name):
    session = login_session(name)
    return session["accessToken"], session["user"]["id"]


def day(time_value):
    return time_value.date().isoformat()


def stamp(time_value):
    return time_value.isoformat(timespec="seconds")


def verify(label, test):
    try:
        test()
    except Exception as ex:
        failures.append(label)
        print("FAIL", label, str(ex), flush=True)
    else:
        print("PASS", label, flush=True)


def command(path, token, body=None, expected=(200,), key=None):
    return call("POST", prefix + path, token, body, expected, key or uuid.uuid4())


def minute_balance(token):
    _, data = call("GET", prefix + "/me/package", token)
    return data["availableMinutes"], data["heldMinutes"]


def vehicle(token, category):
    tag = uuid.uuid4().hex[:8]
    today = datetime.now(timezone.utc).date()
    _, data = call("POST", "/api/fleet/vehicles", token, {
        "registration": "T-" + tag, "make": "EduDrive", "model": "Recette",
        "year": 2024, "licenseCategory": category, "gearbox": "MANUAL",
        "fuelType": "GASOLINE", "tankCapacityLiters": 50,
        "odometerKm": 100, "maintenanceIntervalKm": 10000,
        "insuranceValidFrom": str(today - timedelta(days=30)),
        "insuranceValidUntil": str(today + timedelta(days=365)),
        "inspectionValidUntil": str(today + timedelta(days=365)),
    }, (201,))
    return data["id"]


def main():
    student_token, student = login("salma.eleve")
    other_token, other = login("youssef.eleve")
    staff_token, staff = login("secretariat")
    teacher_token, teacher = login("karim.moniteur")
    print("PASS JWT M1 élève, autre élève, secrétaire et moniteur", flush=True)
    now = datetime.now(timezone.utc).replace(second=0, microsecond=0)
    offset = int(os.getenv("EDUDRIVE_E2E_DAY_OFFSET", "0"))
    future = (now + timedelta(days=5 + offset)).replace(hour=9, minute=0)
    if future.weekday() == 6:
        future += timedelta(days=1)
    _, category = call("POST", prefix + "/lesson-types", staff_token, {
        "name": "Ville – recette " + uuid.uuid4().hex[:6],
        "licenseCategory": "B", "durationMinutes": 60,
    }, (201,))
    lesson_type = category["id"]
    car = vehicle(staff_token, "B")
    wrong_car = vehicle(staff_token, "A")

    def period(path, start, end, token=teacher_token, reason=None):
        return call("POST", prefix + path, token, {
            "instructorId": teacher, "startTime": stamp(start),
            "endTime": stamp(end), "reason": reason,
        }, (201,))[1]

    def availability_and_leave():
        period("/availabilities", future, future + timedelta(hours=7))
        leave = period("/leave-requests", future + timedelta(hours=5),
                       future + timedelta(hours=6), reason="Recette congé")
        assert leave["status"] == "PENDING"
        _, result = command("/leave-requests/" + leave["id"] + "/decisions", staff_token,
                            {"accepted": True})
        assert result["status"] == "APPROVED"
        query = {"start": stamp(future), "end": stamp(future + timedelta(days=1)),
                 "instructorId": teacher}
        assert any(p["id"] == leave["id"] for p in call("GET", prefix + "/instructor-periods",
                                                              teacher_token, query=query)[1])

    verify("disponibilité et approbation de congé", availability_and_leave)
    booking = {"lessonTypeId": lesson_type, "studentId": student, "startTime": stamp(future),
               "instructorId": teacher, "vehicleId": car, "confirm": True}
    lesson = {}
    state = {}

    def slots():
        query = {"date": day(future), "lessonTypeId": lesson_type, "instructorId": teacher,
                 "studentId": student, "vehicleId": car}
        _, options = call("GET", prefix + "/slots", student_token, query=query)
        assert options, "Aucun créneau disponible"
        _, directory = call("GET", prefix + "/instructors", student_token)
        assert any(item["id"] == teacher and "email" not in item for item in directory)
        _, catalog = call("GET", "/api/fleet/catalog", student_token)
        assert any(item["id"] == car and "registration" not in item for item in catalog)
        call("GET", "/api/fleet/catalog", expected=(401,))
        call("GET", "/api/fleet/vehicles", student_token, expected=(403,))

    verify("créneaux avec véhicule et annuaire M1", slots)

    def eligibility():
        _, data = command("/bookings", student_token, {**booking, "vehicleId": wrong_car}, (409,))
        assert data["code"] == "VEHICLE_CATEGORY", data

    verify("refus de véhicule de catégorie incorrecte par M4", eligibility)

    def reserve():
        before = minute_balance(student_token)
        def attempt():
            return command("/bookings", student_token, booking, (201, 409))

        with concurrent.futures.ThreadPoolExecutor(max_workers=2) as pool:
            results = list(pool.map(lambda unused: attempt(), range(2)))
        assert sorted(status for status, _ in results) == [201, 409], results
        lesson.update(next(data for status, data in results if status == 201))
        assert lesson["status"] == "CONFIRMED", lesson
        assert minute_balance(student_token) == (before[0] - 60, before[1] + 60)
        query = {"date": day(future), "studentId": student}
        assert any(x["id"] == lesson["id"] for x in call(
            "GET", prefix + "/calendars/daily", student_token, query=query
        )[1])
        call("GET", prefix + "/lessons/" + lesson["id"], other_token, expected=(403,))

    verify("réservation concurrente, contrôle M1, retenue et confidentialité", reserve)

    def arbitration():
        proposed = future + timedelta(hours=2)
        _, change = command("/lessons/" + lesson["id"] + "/change-requests", student_token, {
            "expectedVersion": lesson["version"], "action": "RESCHEDULE",
            "proposedStart": stamp(proposed), "instructorId": teacher, "vehicleId": car,
            "reason": "PERSONAL", "explanation": "Report de recette",
        }, (201,))
        _, decided = command("/change-requests/" + change["id"] + "/decisions", staff_token,
                             {"accepted": True, "reason": "Validation de recette"})
        assert decided["status"] == "APPROVED", decided
        _, updated = call("GET", prefix + "/lessons/" + lesson["id"], student_token)
        assert datetime.fromisoformat(updated["startTime"]) == proposed
        lesson.update(updated)

    verify("report soumis, arbitré puis visible", arbitration)

    def reassignment():
        _, page = call("POST", prefix + "/planning/lessons/" + lesson["id"] + "/reassignment-proposals",
                      staff_token, {"studentId": student, "lessonTypeId": lesson_type,
                                    "fromDate": day(future), "days": 1,
                                    "instructorIds": [teacher], "vehicleIds": [car], "limit": 10})
        assert page, "Aucune réaffectation proposée"

    verify("réaffectation assistée", reassignment)

    def export_and_cancel():
        query = {"start": stamp(future), "end": stamp(future + timedelta(days=1)), "studentId": student}
        _, ics = call("GET", prefix + "/planning/calendar.ics", student_token, query=query)
        assert b"BEGIN:VCALENDAR" in ics and lesson["id"].encode() in ics
        before = minute_balance(student_token)
        key = uuid.uuid4()
        body = {"expectedVersion": lesson["version"], "reason": "PERSONAL"}
        path = "/lessons/" + lesson["id"] + "/cancellations"
        for _ in range(2):
            assert command(path, student_token, body, key=key)[1]["status"] == "CANCELLED"
        assert minute_balance(student_token) == (before[0] + 60, before[1] - 60)

    verify("ICS et restitution des heures une seule fois", export_and_cancel)

    def flash_and_socket():
        start = now + timedelta(hours=12 + offset * 2)
        end = start + timedelta(hours=2)
        period("/availabilities", start, end)
        headers = {"Authorization": "Bearer " + student_token}
        ws = create_connection("ws://" + parsed.netloc + "/ws/planning",
                               header=headers, suppress_origin=True, timeout=8)
        try:
            _, wait = command("/planning/waitlist", student_token, {
                "studentId": student, "lessonTypeId": lesson_type, "instructorId": teacher,
                "vehicleId": car, "fromTime": stamp(start), "toTime": stamp(end),
            }, (201,))
            assert wait["status"] == "ACTIVE", wait
            event = json.loads(ws.recv())
            assert event["entityId"] == wait["id"] and event["type"] == "WaitlistJoined", event
            _, flash = command("/planning/flash-slots", staff_token, {
                "lessonTypeId": lesson_type, "instructorId": teacher,
                "vehicleId": car, "startTime": stamp(start),
            }, (201,))
            _, booked = command("/planning/flash-slots/" + flash["id"] + "/claims", student_token,
                                {"studentId": student, "acceptShortNotice": True})
            assert booked["status"] == "CONFIRMED", booked
            state["flash_lesson"] = booked["id"]
        finally:
            ws.close()

    verify("liste d’attente, WebSocket authentifié et attribution flash", flash_and_socket)

    def incident_notification():
        if "flash_lesson" not in state:
            raise AssertionError("Le scénario flash doit avoir confirmé une leçon")
        ws = create_connection("ws://" + parsed.netloc + "/ws/planning",
                               header={"Authorization": "Bearer " + student_token},
                               suppress_origin=True, timeout=12)
        try:
            call("POST", "/api/fleet/vehicles/" + car + "/incidents", staff_token, {
                "description": "Incident de recette", "severity": "HIGH",
                "lessonReference": state["flash_lesson"],
            }, (201,), uuid.uuid4())
            event = json.loads(ws.recv())
            assert event["type"] == "VehicleUnavailableAffectsLesson", event
            assert event["entityId"] == state["flash_lesson"], event
            deadline = time.monotonic() + 12
            while time.monotonic() < deadline:
                _, notifications = call("GET", "/api/notifications", staff_token)
                if any(n["eventType"] == "FLEET_INCIDENT" for n in notifications):
                    return
                time.sleep(0.5)
            raise AssertionError("Notification FLEET_INCIDENT non reçue")
        finally:
            ws.close()

    def practical_exam():
        start = future + timedelta(hours=3)
        _, exam = command("/planning/practical-sessions", staff_token, {
            "licenseCategory": "B", "instructorId": teacher, "vehicleId": car,
            "startTime": stamp(start), "endTime": stamp(start + timedelta(hours=1)),
            "capacity": 2, "location": "Recette",
        }, (201,))
        path = "/planning/practical-sessions/" + exam["id"] + "/registrations"
        assert command(path, other_token, {"studentId": other}, (409,))[1]["code"] == "STUDENT_NOT_READY"
        if os.getenv("EDUDRIVE_E2E_READY_STUDENT") == "1":
            assert command(path, student_token, {"studentId": student}, (201,))[1]["status"] == "ACTIVE"
        else:
            print("INFO Inscription positive non exercée, aucun candidat prêt chargé.", flush=True)
        return exam

    verify("session pratique et décision du fournisseur réel M3", practical_exam)
    verify("incident M4, événement M2 et notification persistée", incident_notification)

    def permissions():
        call("GET", prefix + "/instructors", expected=(401,))
        call("GET", prefix + "/admin/students", student_token, expected=(403,))
        call("GET", prefix + "/exams/students/" + other + "/readiness", student_token, expected=(403,))
        call("GET", prefix + "/exams/students/" + student + "/readiness", expected=(401,))

    verify("refus M1 et M3 sur les périmètres interdits", permissions)
    verify("catalogue de gestion M4 protégé contre l’anonyme",
           lambda: call("GET", "/api/fleet/vehicles", expected=(401, 403)))
    verify("notifications privées M4 protégées contre l’anonyme",
           lambda: call("GET", "/api/notifications", expected=(401, 403)))
    print(f"Scénarios en échec : {len(failures)}")
    return int(bool(failures))


def android_fixture(output, device_port):
    """Prépare une réservation Android et les codes du compte TOTP de démonstration."""
    import base64
    import hashlib
    import hmac
    from pathlib import Path

    staff_token, _ = login("secretariat")
    teacher_token, teacher = login("karim.moniteur")
    _, lesson_type = call("POST", prefix + "/lesson-types", staff_token, {
        "name": "Recette Android " + uuid.uuid4().hex[:6],
        "licenseCategory": "B", "durationMinutes": 60,
    }, (201,))
    car = vehicle(staff_token, "B")
    start = (datetime.now(timezone.utc) + timedelta(days=10)).replace(
        hour=9, minute=0, second=0, microsecond=0
    )
    if start.weekday() == 6:
        start += timedelta(days=1)
    call("POST", prefix + "/availabilities", teacher_token, {
        "instructorId": teacher, "startTime": stamp(start),
        "endTime": stamp(start + timedelta(hours=3)),
    }, (201,))
    # Secret exclusivement issu de la fixture M1 et utilisé sur la base de recette.
    secret = base64.b32decode("JBSWY3DPEHPK3PXP")
    window = int(time.time() // 30)
    codes = {}
    for moment in range(window - 4, window + 120):
        mac = hmac.new(secret, moment.to_bytes(8, "big"), hashlib.sha1).digest()
        offset = mac[-1] & 15
        number = int.from_bytes(mac[offset:offset + 4], "big") & 0x7fff_ffff
        codes[str(moment)] = f"{number % 1000000:06d}"
    device_url = f"http://127.0.0.1:{device_port}"
    Path(output).write_text(json.dumps({
        "EDUDRIVE_API_URL": device_url,
        "EDUDRIVE_BACKEND_TEST_URL": device_url,
        "EDUDRIVE_TEST_PASSWORD": password,
        "EDUDRIVE_TEST_TOTP_CODES": json.dumps(codes),
        "EDUDRIVE_ANDROID_FIXTURE": json.dumps({
            "date": day(start), "instructorId": teacher, "vehicleId": car,
            "lessonTypeId": lesson_type["id"],
        }),
    }), encoding="utf-8")


def socket_renewal():
    session = login_session("salma.eleve")
    url = "ws://" + parsed.netloc + "/ws/planning"
    def connect(token, timeout=6):
        return create_connection(url, header={"Authorization": "Bearer " + token},
                                 suppress_origin=True, timeout=timeout)
    ttl = session["expiresIn"]
    assert 2 <= ttl <= 30, "Démarrer le serveur de test avec un JWT court (2 à 30 s)."
    ws = connect(session["accessToken"], ttl + 8)
    try:
        close = ws.recv_frame()
        assert close.opcode == 8 and int.from_bytes(close.data[:2], "big") == 4001
    finally:
        ws.close()
    call("GET", prefix + "/instructors", session["accessToken"], expected=(401,))
    _, renewed = call("POST", prefix + "/auth/refresh", body={"refreshToken": session["refreshToken"]})
    retry = connect(renewed["accessToken"])
    retry.close()
    call("POST", prefix + "/auth/logout", body={"refreshToken": renewed["refreshToken"]},
         expected=(204,))
    call("POST", prefix + "/auth/refresh", body={"refreshToken": renewed["refreshToken"]},
         expected=(401,))
    print("PASS JWT expiré, fermeture 4001, renouvellement M1, reconnexion et révocation")


if __name__ == "__main__":
    if sys.argv[1:] == ["--socket-renewal"]:
        socket_renewal()
    elif len(sys.argv) == 4 and sys.argv[1] == "--android-fixture":
        android_fixture(sys.argv[2], int(sys.argv[3]))
    else:
        sys.exit(main())
