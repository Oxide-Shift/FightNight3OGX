"""Run the real inbox against a temporary SQLite database on localhost."""
from contextlib import closing, contextmanager
import http.client
from io import BytesIO
import os
from types import SimpleNamespace
import importlib.util
import json
from http.server import HTTPServer
from pathlib import Path
import sqlite3
import tempfile
from threading import Thread
import unittest
import uuid

path = Path(__file__).resolve().parents[1]/"tools/reporting/crash_inbox.py"
spec = importlib.util.spec_from_file_location("inbox", path)
inbox = importlib.util.module_from_spec(spec)
spec.loader.exec_module(inbox)


@contextmanager
def inbox_transport():
    if os.environ.get("FN3_TEST_HTTP_IN_MEMORY") == "1":
        server = SimpleNamespace()
        def request(method, path, body=None, auth=None):
            data = json.dumps(body).encode() if body is not None else b""
            head = [f"{method} {path} HTTP/1.0", "Host: localhost", "Content-Type: application/json",
                    f"Content-Length: {len(data)}"]
            if auth:
                head.append("Authorization: Bearer "+auth)
            incoming = BytesIO(("\r\n".join(head)+"\r\n\r\n").encode()+data)
            outgoing = BytesIO()
            class Wire:
                def makefile(self, mode, *args):
                    return incoming
                def sendall(self, packet):
                    outgoing.write(packet)
            inbox.Inbox(Wire(), ("127.0.0.1", 0), server)
            response = http.client.HTTPResponse(SimpleNamespace(makefile=lambda mode: BytesIO(outgoing.getvalue())))
            response.begin()
            return response.status, response.read(), response.getheader("X-FightNight-Inbox")
        yield server, request
        return
    with HTTPServer(("127.0.0.1", 0), inbox.Inbox) as server:
        def request(method, path, body=None, auth=None):
            with closing(http.client.HTTPConnection(*server.server_address, timeout=5)) as conn:
                headers = {"Content-Type": "application/json"}
                if auth:
                    headers["Authorization"] = "Bearer "+auth
                conn.request(method, path, json.dumps(body) if body is not None else None, headers)
                response = conn.getresponse()
                return response.status, response.read(), response.getheader("X-FightNight-Inbox")
        worker = Thread(target=server.serve_forever, daemon=True)
        worker.start()
        try:
            yield server, request
        finally:
            server.shutdown()
            worker.join()

class Reports(unittest.TestCase):
    def test_consent_delivery_and_private_digest(self):
        with tempfile.TemporaryDirectory() as tmp, inbox_transport() as (server, request):
            server.database = Path(tmp)/"inbox.sqlite3"
            server.reader = "fixture-reader"
            with closing(sqlite3.connect(server.database)) as db, db:
                inbox.initialize(db)
            report = dict(id=str(uuid.uuid4()), version="0.4.0-alpha.28", component="game",
                          exit=139, pc="020493cc", event="DOWN", round=2, height=900, renderer="vulkan", android=33)
            self.assertEqual(request("GET", "/v1/health"), (200, b"", "1"))
            for _ in range(2):
                self.assertEqual(request("POST", "/v1/reports", report)[0], 201)
            self.assertEqual(request("POST", "/v1/reports", dict(report, id=str(uuid.uuid4()), event="COUNT"))[0], 201)
            self.assertEqual(request("POST", "/v1/reports", dict(report, player_name="extra field"))[0], 400)
            self.assertEqual(request("POST", "/v1/reports", dict(report, event="unexpected text"))[0], 400)
            self.assertEqual(request("GET", "/v1/digest")[0], 401)
            self.assertEqual(request("GET", "/v1/digest", auth="wrong")[0], 401)
            rows = json.loads(request("GET", "/v1/digest", auth=server.reader)[1])
            self.assertEqual(len(rows), 1)
            self.assertEqual(rows[0]["reports"], 2)
            self.assertEqual(set(rows[0]["events"].split(",")), {"DOWN", "COUNT"})
            self.assertNotIn("id", rows[0])
            crashes = "/v1/crashes?version=0.4.0-alpha.28&exit=139"
            self.assertEqual(request("GET", crashes)[0], 401)
            def individual():
                return json.loads(request("GET", crashes, auth=server.reader)[1])
            self.assertEqual(len(individual()), 2)
            self.assertTrue(all(r["context"] is None and r["android"]==33 for r in individual()))
            context = dict(manufacturer="AYN", model="Thor", abi="arm64-v8a", milestone="frame", elapsed_ms=1250,
                           last_frame=60, call_target=None, msaa=2, anisotropy=4, fps_limit=60)
            extended = dict(report, context=context)
            for _ in range(2):
                self.assertEqual(request("POST", "/v1/crashes", extended)[0], 201)
            details = individual()
            self.assertEqual(len(details), 2)
            self.assertEqual([r["context"] for r in details if r["context"]], [context])
            self.assertEqual(request("POST","/v1/crashes",dict(extended, height=720))[0],400)
            for change in ({"filename":"private.iso"},{"last_frame":-1},{"milestone":"free text"},
                           {"model":"bad\nmodel"},{"msaa":True},{"call_target":"00000000"}):
                self.assertEqual(request("POST","/v1/crashes",dict(extended,context=dict(context,**change)))[0],400)
            call = dict(extended,id=str(uuid.uuid4()), exit=41, pc="002dabcd",
                        context=dict(context,call_target="00000000"))
            self.assertEqual(request("POST","/v1/crashes",call)[0],201)
            self.assertEqual(request("POST","/v1/reports",{k:v for k,v in call.items() if k!="context"})[0],201)
            self.assertEqual(request("GET","/v1/crashes?exit=99999999999999999999",auth=server.reader)[0],400)
            issue = dict(id=str(uuid.uuid4()), version="0.4.0-alpha.65", android=33, reason=-106,
                         stage="verify", format="xiso", bytes=2405171200, title="45410086",
                         region="00000001", revision=2, sha256="a"*64)
            basic = dict(report, id=issue["id"], component="launcher", event="LAUNCHER",
                         exit=-106, pc="unknown", renderer="none", round=0, height=0, version=issue["version"])
            self.assertEqual(request("POST", "/v1/reports", basic)[0], 201)
            self.assertEqual(request("GET", "/v1/import-digest")[0], 401)
            def imports():
                return json.loads(request("GET", "/v1/import-digest", auth=server.reader)[1])
            self.assertEqual(imports()[0]["reports"], 1)
            self.assertIsNone(imports()[0]["sha256"])
            for _ in range(2):
                self.assertEqual(request("POST", "/v1/imports", issue)[0], 201)
            self.assertEqual(len(imports()), 1)
            self.assertEqual(imports()[0]["sha256"], "a"*64)
            self.assertEqual(imports()[0]["reports"], 1)
            for change in ({"filename":"private.iso"}, {"sha256":"invalid"}, {"format":"arbitrary"},
                           {"reason":139}, {"bytes":-2}, {"revision":True}, {"region":"not-hex!"}):
                self.assertEqual(request("POST", "/v1/imports", dict(issue, **change))[0], 400)
            missing = dict(issue, id=str(uuid.uuid4()), stage="open", format="unknown", bytes=-1,
                           reason=-114, title=None, region=None, revision=None, sha256=None)
            self.assertEqual(request("POST", "/v1/imports", missing)[0], 201)
            details = dict(device=dict(model="Thor", cpu_cores=8, low_memory=False, thermal_status=0),
                           rom=dict(origin="import",layout="xiso", source_xbe_sha256="a"*64,
                                    disc_files_sha256="c"*64, files=901),
                           failure=dict(address_kind="native_module_offset",signal_from_exit=11,guest_ms=81))
            rich=dict(extended,details=details)
            for _ in range(2):
                self.assertEqual(request("POST","/v2/crashes",rich)[0],201)
            self.assertEqual([r["details"] for r in individual() if r["details"]], [details])
            self.assertEqual(request("POST","/v2/crashes",dict(rich,details=dict(details,rom={})))[0],201)
            self.assertEqual([r["details"] for r in individual() if r["details"]],[details])
            conflicting=dict(details,rom=dict(details["rom"],files=900))
            self.assertEqual(request("POST","/v2/crashes",dict(rich,details=conflicting))[0],400)
            for group,extra in (("rom",{"path":"private"}),("device",{"serial":"private"}),
                                ("failure",{"log":"private"}),("device",{"cpu_cores":True})):
                bad=dict(details);bad[group]=dict(details[group],**extra)
                self.assertEqual(request("POST","/v2/crashes",dict(rich,details=bad))[0],400)
            extended_details=dict(details,device=dict(details["device"],host_page_bytes=16384,presentation_displays=0),
                                  failure=dict(details["failure"],fault_location="outside_game_module",native_return_offset="01234567",fault_module="runner",module_pc="0000000000000120"))
            candidate=dict(rich,id=str(uuid.uuid4()),version="0.4.0-alpha.78.3",details=extended_details)
            self.assertEqual(request("POST","/v3/crashes",candidate)[0],201)
            self.assertEqual(request("POST","/v2/crashes",candidate)[0],400)
            bad=dict(extended_details,failure=dict(extended_details["failure"],native_return_offset="/private/path"))
            self.assertEqual(request("POST","/v3/crashes",dict(candidate,details=bad))[0],400)
            # Schema v4: identity, settings, timing and a scrubbed log tail. Old routes keep rejecting the new keys.
            v4_device=dict(extended_details["device"],app_version_code=94,firmware_build="AYN_Thor_20261101",
                           security_patch="2026-10-01",display_count=2,lower_display="1240x1080@60000",controllers="2020:0111")
            v4_failure=dict(extended_details["failure"],renderer_mode="vulkan",pipelined_frames=False,widescreen=True,in_bout=True,
                            sleeping=False,gpu_device_lost=False,gpu_init_failed=False,pace_work_us=18376,pace_gpu_wait_us=5296,
                            soft_targets="format=12 front=0 conflict=3 depth=0",gpu_name="Adreno (TM) 740",gpu_driver="512.744.0",
                            gpu_vendor_id="5143",log_tail="[Fight Night] renderer Vulkan\nFNR3/1 MILESTONE bout\n",log_lines=2)
            v4_details=dict(extended_details,device=v4_device,failure=v4_failure)
            v4_report=dict(candidate,id=str(uuid.uuid4()),version="0.4.0-alpha.80",details=v4_details)
            self.assertEqual(request("POST","/v3/crashes",v4_report)[0],400)
            self.assertEqual(request("POST","/v3/crashes",dict(v4_report,details=extended_details))[0],201)
            self.assertEqual(request("POST","/v4/crashes",v4_report)[0],201)
            v4_rows=json.loads(request("GET","/v1/crashes?version=0.4.0-alpha.80&exit=%d" % v4_report["exit"],auth=server.reader)[1])
            stored=[r["details"] for r in v4_rows if r["details"] and r["details"]["device"].get("app_version_code")==94]
            self.assertEqual(stored,[v4_details])
            for change in ({"log_tail":"café\n"},{"log_tail":"x"*6001},{"log_lines":41},{"gpu_driver":"/data/x"}):
                self.assertEqual(request("POST","/v4/crashes",dict(v4_report,id=str(uuid.uuid4()),
                                         details=dict(v4_details,failure=dict(v4_failure,**change))))[0],400)
            self.assertEqual(request("POST","/v4/crashes",dict(v4_report,id=str(uuid.uuid4()),
                                     details=dict(v4_details,device=dict(v4_device,controllers="Matt's pad"))))[0],400)
            # Player problem report (Alpha 84.4): exit 0 with the kind the player picked; free text and crashes refuse it.
            problem_failure=dict(v4_failure,problem="sound")
            problem_failure.pop("signal_from_exit",None)
            problem_report=dict(v4_report,id=str(uuid.uuid4()),exit=0,details=dict(v4_details,failure=problem_failure))
            self.assertEqual(request("POST","/v4/crashes",problem_report)[0],201)
            for bad in (dict(problem_report,id=str(uuid.uuid4()),details=dict(v4_details,failure=dict(problem_failure,problem="it went quiet"))),
                        dict(problem_report,id=str(uuid.uuid4()),exit=139)):
                self.assertEqual(request("POST","/v4/crashes",bad)[0],400)
            # The player's optional note (Alpha 84.5): one printable line, any language, 280 characters at most.
            for good in ("The crowd and punches went quiet in round 3", "Plus de son au round 2, la musique continuait", "x"*280):
                self.assertEqual(request("POST","/v4/crashes",dict(problem_report,id=str(uuid.uuid4()),
                                 details=dict(v4_details,failure=dict(problem_failure,note=good))))[0],201)
            for bad in ("x"*281, "line one\nline two", " padded ", "", 5):
                self.assertEqual(request("POST","/v4/crashes",dict(problem_report,id=str(uuid.uuid4()),
                                 details=dict(v4_details,failure=dict(problem_failure,note=bad))))[0],400)
            no_kind={k: v for k, v in problem_failure.items() if k != "problem"}
            self.assertEqual(request("POST","/v4/crashes",dict(problem_report,id=str(uuid.uuid4()),
                             details=dict(v4_details,failure=dict(no_kind,note="sound stopped"))))[0],400)
            self.assertEqual(request("POST","/v4/crashes",dict(problem_report,id=str(uuid.uuid4()),exit=139,
                             details=dict(v4_details,failure=dict(v4_failure,note="sound stopped"))))[0],400)
            old_shape=dict(problem_report,id=str(uuid.uuid4()),details=dict(extended_details,failure=dict(extended_details["failure"],problem="sound")))
            self.assertEqual(request("POST","/v3/crashes",old_shape)[0],400)  # only v4 knows the field
            import_details=dict(details,failure={})
            for _ in range(2):
                self.assertEqual(request("POST","/v2/imports",dict(issue,details=import_details))[0],201)
            self.assertEqual(request("GET","/v2/imports")[0],401)
            rows=json.loads(request("GET","/v2/imports?exit=-106",auth=server.reader)[1])
            self.assertEqual(len(rows),1)
            self.assertEqual(rows[0]["details"],import_details)
            self.assertEqual(request("POST","/v2/imports",dict(issue,details=import_details,sha256=None))[0],400)
            v4_import=dict(details,device=v4_device,failure={})
            self.assertEqual(request("POST","/v4/imports",dict(issue,id=str(uuid.uuid4()),details=v4_import))[0],201)
            self.assertEqual(request("POST","/v3/imports",dict(issue,id=str(uuid.uuid4()),details=v4_import))[0],400)
            # Alpha 83: discs unpacked from a 7z archive report that container.
            sevenz=dict(issue,id=str(uuid.uuid4()),format="7z",details=dict(import_details,rom=dict(import_details["rom"],container="7z")))
            self.assertEqual(request("POST","/v4/imports",sevenz)[0],201)
            self.assertEqual(request("POST","/v4/imports",dict(sevenz,id=str(uuid.uuid4()),
                             details=dict(import_details,rom=dict(import_details["rom"],container="rar"))))[0],400)
            # Alpha 84.2: a low-memory kill reported by the launcher carries the breadcrumb and the languages.
            killed=dict(id=str(uuid.uuid4()),version="84.2.0",component="launcher",exit=0,pc="unknown",event="LAUNCHER",
                        round=0,height=0,renderer="none",android=33,
                        context=dict(manufacturer="AYN",model="AYN Thor",abi="arm64-v8a",milestone=None,elapsed_ms=None,
                                     last_frame=None,call_target=None,msaa=None,anisotropy=None,fps_limit=None),
                        details=dict(device=dict(v4_device,launcher_language="fr",game_language="en"),rom={},
                                     failure=dict(android_exit_reason=3,importance=100,process_pss_kib=84293,process_rss_kib=192940,
                                                  last_activity="prepare",last_stage=2,child_rss_kib=5242880,
                                                  child_peak_rss_kib=6291456,breadcrumb_age_s=12)))
            self.assertEqual(request("POST","/v4/crashes",killed)[0],201)
            for change in ({"last_activity":"browsing"},{"last_stage":7},{"breadcrumb_age_s":-1},{"child_rss_kib":"lots"}):
                bad=dict(killed,id=str(uuid.uuid4()),details=dict(killed["details"],failure=dict(killed["details"]["failure"],**change)))
                self.assertEqual(request("POST","/v4/crashes",bad)[0],400)
            self.assertEqual(request("POST","/v4/crashes",dict(killed,id=str(uuid.uuid4()),
                             details=dict(killed["details"],device=dict(v4_device,launcher_language="de"))))[0],400)


class Checkins(unittest.TestCase):
    def test_anonymous_device_count(self):
        with tempfile.TemporaryDirectory() as tmp, inbox_transport() as (server, request):
            server.database = Path(tmp)/"inbox.sqlite3"
            server.reader = "fixture-reader"
            with closing(sqlite3.connect(server.database)) as db, db:
                inbox.initialize(db)
            thor = dict(id=str(uuid.uuid4()), version="0.4.0-alpha.83", version_code=105, android=33,
                        device="thor", displays=2, playing=False)
            self.assertEqual(request("POST", "/v1/checkin", thor)[0], 204)
            self.assertEqual(request("POST", "/v1/checkin", dict(thor, playing=True))[0], 204)
            phone = dict(thor, id=str(uuid.uuid4()), device="phone", displays=1)
            self.assertEqual(request("POST", "/v1/checkin", phone)[0], 204)
            # Only the fixed schema: plain maker/model names (Alpha 84.4+), no free text, serials or extra fields.
            for change in ({"device": "SM-S918B"}, {"model": "Thor\nAYN"}, {"maker": "x"*65}, {"serial": "R5CT"},
                           {"id": "not-a-uuid"}, {"playing": 1},
                           {"displays": 0}, {"version": "free text"}, {"android": 29}, {"version_code": True}):
                self.assertEqual(request("POST", "/v1/checkin", dict(thor, **change))[0], 400)
            self.assertEqual(request("POST", "/v1/checkin", {k: v for k, v in thor.items() if k != "playing"})[0], 400)
            self.assertEqual(request("GET", "/v1/devices")[0], 401)
            rows = json.loads(request("GET", "/v1/devices", auth=server.reader)[1])
            total = next(r for r in rows if r["grouping"] == "all")
            self.assertEqual((total["ever"], total["active_24h"], total["open_now"], total["playing_now"], total["new_7d"]), (2, 2, 2, 1, 2))
            self.assertEqual({r["name"]: r["active_30d"] for r in rows if r["grouping"] == "device"}, {"thor": 1, "phone": 1})
            self.assertTrue(all("id" not in r for r in rows))
            # Launcher language (optional, en/fr only): earlier apps without it keep counting; a later check-in
            # without the field keeps the language already known.
            french = dict(phone, id=str(uuid.uuid4()), language="fr")
            self.assertEqual(request("POST", "/v1/checkin", french)[0], 204)
            self.assertEqual(request("POST", "/v1/checkin", {k: v for k, v in french.items() if k != "language"})[0], 204)
            for bad in ("de", "French", 1, None):
                self.assertEqual(request("POST", "/v1/checkin", dict(phone, id=str(uuid.uuid4()), language=bad))[0], 400)
            rows = json.loads(request("GET", "/v1/devices", auth=server.reader)[1])
            self.assertEqual({r["name"]: r["active_30d"] for r in rows if r["grouping"] == "language"}, {None: 2, "fr": 1})
            # Maker and model (Alpha 84.4+): grouped by device name; playing_model counts who played on it.
            named = dict(thor, id=str(uuid.uuid4()), version="84.4.0", version_code=110, maker="AYN", model="AYN Thor", playing=True)
            self.assertEqual(request("POST", "/v1/checkin", named)[0], 204)
            self.assertEqual(request("POST", "/v1/checkin", dict(named, id=str(uuid.uuid4()), playing=False))[0], 204)
            self.assertEqual(request("POST", "/v1/checkin", dict(phone, id=str(uuid.uuid4()), maker="samsung", model="SM-S918B"))[0], 204)
            rows = json.loads(request("GET", "/v1/devices", auth=server.reader)[1])
            self.assertEqual({r["name"]: r["active_30d"] for r in rows if r["grouping"] == "model"},
                             {"AYN AYN Thor": 2, "samsung SM-S918B": 1})
            self.assertEqual({r["name"]: (r["active_30d"], r["playing_now"]) for r in rows if r["grouping"] == "playing_model"},
                             {"AYN AYN Thor": (1, 1)})
            # A database from before the column gains it on startup.
            legacy = Path(tmp)/"legacy.sqlite3"
            with closing(sqlite3.connect(legacy)) as db, db:
                db.execute("""CREATE TABLE devices (id TEXT PRIMARY KEY, first_seen INTEGER NOT NULL, last_seen INTEGER NOT NULL,
                    last_playing INTEGER, version TEXT, version_code INTEGER, android INTEGER, device TEXT, displays INTEGER)""")
                inbox.initialize(db)
                self.assertTrue({"language", "maker", "model"} <= {row[1] for row in db.execute("PRAGMA table_info(devices)")})
            # Windows and expiry, with a controlled clock.
            now = 2_000_000_000
            path = Path(tmp)/"clock.sqlite3"
            with closing(sqlite3.connect(path)) as db, db:
                inbox.initialize(db)
            old = dict(thor, id=str(uuid.uuid4()))
            inbox.checkin(path, old, now - 200*86400)
            inbox.checkin(path, dict(thor, id=str(uuid.uuid4())), now - 20*86400)
            inbox.checkin(path, dict(phone, id=str(uuid.uuid4()), playing=True), now - 3*86400)
            inbox.checkin(path, dict(phone, id=str(uuid.uuid4())), now - 60)
            # Every write expires installs unseen for 180 days, so the 200-day-old install is already gone.
            total = inbox.device_rows(path, now)[0]
            self.assertEqual((total["ever"], total["active_30d"], total["active_7d"], total["active_24h"], total["open_now"], total["playing_now"]),
                             (3, 3, 2, 1, 1, 0))
            inbox.checkin(path, dict(phone, id=str(uuid.uuid4())), now)
            self.assertEqual(inbox.device_rows(path, now)[0]["ever"], 4)
            # "Open now" follows each install's check-in interval: 10 minutes before FAST_CHECKIN_CODE, 5 from it.
            fast = dict(phone, version="84.4.0", version_code=inbox.FAST_CHECKIN_CODE)
            slow_open = dict(phone, id=str(uuid.uuid4()), playing=True)
            fast_gone = dict(fast, id=str(uuid.uuid4()), playing=True)
            fast_open = dict(fast, id=str(uuid.uuid4()))
            inbox.checkin(path, slow_open, now - 12*60)
            inbox.checkin(path, fast_gone, now - 9*60)
            inbox.checkin(path, fast_open, now - 7*60)
            total = inbox.device_rows(path, now)[0]
            self.assertEqual((total["open_now"], total["playing_now"]), (4, 1))  # 2 earlier + slow_open + fast_open
            with closing(sqlite3.connect(path)) as db:
                self.assertIsNone(db.execute("SELECT 1 FROM devices WHERE id=?", (old["id"],)).fetchone())
    def test_play_time_and_daily_counts(self):
        with tempfile.TemporaryDirectory() as folder:
            path = Path(folder)/"r.sqlite3"
            day = 1_800_000_000 // 86400 * 86400
            def one(playing=True, code=113, install=None):
                return dict(id=install or str(uuid.uuid4()), version="84.7.0", version_code=code, android=34, device="thor",
                            displays=2, playing=playing)
            with closing(sqlite3.connect(path)) as db, db:
                inbox.initialize(db, day)
            a, b = one(), one()
            # a: launcher, 10 minutes of play, back in the launcher, then a second session of 5 minutes.
            for minute, playing in ((600,False),(601,True),(606,True),(611,True),(612,False),(615,True),(620,True)):
                inbox.checkin(path, dict(a, playing=playing), day+minute*60)
            # b: a gap past the 8-minute window is a new session, and the gap is not play time.
            for minute in (610, 615, 640):
                inbox.checkin(path, b, day+minute*60)
            inbox.sample_usage(path, day+616*60)
            inbox.sample_usage(path, day+700*60)
            # An older app checks in every 10 minutes; its gaps still count.
            old = one(code=100)
            inbox.checkin(path, old, day+800*60)
            inbox.checkin(path, old, day+810*60)
            s = inbox.usage_stats(path, day+811*60)
            self.assertEqual(s["days"], [dict(day=inbox.utc_day(day), partial=True, new=3, opened=3, played=3, peak_playing=2,
                peak_hour=10, avg_playing=1.0, minutes=30, sessions=5)])
            self.assertEqual(s["playtime"], dict(minutes=dict(d1=30, d7=30, d30=30, all=30), sessions=dict(d1=5, d7=5, d30=5, all=5)))
            stamp = inbox.utc_day(day)
            self.assertEqual(s["hours"], [dict(hour=stamp+"T11:00Z", playing_max=0, playing_avg=0.0),
                                          dict(hour=stamp+"T10:00Z", playing_max=2, playing_avg=2.0)])
            self.assertEqual(s["players"], dict(installs_ever=3, opened=dict(d1=3, d7=3, d30=3), played=dict(d1=3, d7=3, d30=3),
                open_now=1, playing_now=1, peak=dict(playing=2, at=stamp+"T10:00Z")))
            self.assertEqual((s["sample_minutes"], s["history_since"]), (1, stamp))
            # Across midnight the minutes are split, the session stays on the day it started, and a counts on both days.
            inbox.checkin(path, dict(a), day+86400-60)
            inbox.checkin(path, dict(a), day+86400+240)
            inbox.checkin(path, dict(a, playing=False), day+86400+300)
            today, yesterday = inbox.usage_stats(path, day+86400+300)["days"]
            self.assertEqual((today["new"], today["opened"], today["played"], today["minutes"], today["sessions"]), (0,1,1,4,0))
            self.assertEqual((yesterday["minutes"], yesterday["sessions"], "partial" in yesterday), (31,6,False))
            # A device asleep for nine hours with the game open: only the awake minutes on either side count.
            sleeper = one()
            for minute in (400, 405, 405+540, 405+545):
                inbox.checkin(path, sleeper, day+86400+minute*60)
            s = inbox.usage_stats(path, day+86400+950*60)
            self.assertEqual((s["days"][0]["minutes"], s["days"][0]["sessions"]), (14,2))
            # The last 24 hours reach back past midnight but leave out yesterday morning's play.
            self.assertEqual((s["playtime"]["minutes"]["d1"], s["playtime"]["minutes"]["d7"]), (15,45))
            # Forgetting old installs and hours leaves the all-time figures alone.
            later = day+200*86400
            inbox.checkin(path, one(playing=False), later)
            inbox.sample_usage(path, later)
            s = inbox.usage_stats(path, later)
            self.assertEqual((s["players"]["installs_ever"], s["players"]["played"]["d30"], s["playtime"]["minutes"]["all"],
                              s["playtime"]["minutes"]["d30"]), (5,0,45,0))
            self.assertEqual(len(inbox.usage_stats(path, later, days=1)["days"]), 1)
            with closing(sqlite3.connect(path)) as db:
                self.assertEqual(db.execute("SELECT count(*) FROM usage_hours").fetchone()[0], 1)
                self.assertNotIn(a["id"], "\n".join(db.iterdump()))

    def test_daily_counts_start_from_an_existing_database(self):
        with tempfile.TemporaryDirectory() as folder:
            path = Path(folder)/"r.sqlite3"
            day = 1_800_000_000 // 86400 * 86400
            now = day+3600
            with closing(sqlite3.connect(path)) as db, db:
                db.execute("""CREATE TABLE devices (id TEXT PRIMARY KEY, first_seen INTEGER NOT NULL, last_seen INTEGER NOT NULL,
                    last_playing INTEGER, version TEXT, version_code INTEGER, android INTEGER, device TEXT, displays INTEGER)""")
                here = str(uuid.uuid4())
                db.executemany("INSERT INTO devices VALUES (?,?,?,?,'84.7.0',113,34,'thor',2)", [
                    (here, day-3*86400, day+1800, day-86400), (str(uuid.uuid4()), day-3*86400, day+60, day+60),
                    (str(uuid.uuid4()), day-86400, day-80000, None)])
                inbox.initialize(db, now)
                inbox.initialize(db, now+60)  # a restart changes nothing
            report = dict(id=here, version="84.7.0", version_code=113, android=34, device="thor", displays=2, playing=True)
            inbox.checkin(path, report, now)
            s = inbox.usage_stats(path, now)
            self.assertEqual([(r["new"], r["opened"], r["played"]) for r in s["days"]], [(0,2,2),(1,None,None),(2,None,None)])
            self.assertEqual((s["players"]["installs_ever"], s["players"]["played"]["d1"]), (3,2))

    def test_stats_route_needs_the_reader_key(self):
        with tempfile.TemporaryDirectory() as folder, inbox_transport() as (server, request):
            server.database, server.reader = Path(folder)/"r.sqlite3", "k"*43
            with closing(sqlite3.connect(server.database)) as db, db:
                inbox.initialize(db)
            self.assertEqual(request("GET", "/v1/stats")[0], 401)
            status, body, *_ = request("GET", "/v1/stats", auth=server.reader)
            self.assertEqual((status, set(json.loads(body))),
                             (200, {"made","sample_minutes","history_since","players","playtime","days","hours"}))
            self.assertEqual(request("GET", "/v1/stats?days=30", auth=server.reader)[0], 200)
            for bad in ("days=0", "days=x", "days=30&days=2", "other=1"):
                self.assertEqual(request("GET", "/v1/stats?"+bad, auth=server.reader)[0], 400)


if __name__ == "__main__":
    unittest.main()
