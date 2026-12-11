from pathlib import Path
from reportlab.pdfgen import canvas
from reportlab.lib.colors import HexColor, white
from reportlab.lib.pagesizes import landscape, letter
from reportlab.pdfbase.pdfmetrics import stringWidth
import textwrap

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "docs" / "CONTROLLER-CHEAT-SHEET.pdf"
W, H = landscape(letter)
NAVY = HexColor("#17324d")
TEAL = HexColor("#137b80")
INK = HexColor("#203345")
MUTED = HexColor("#526473")
PALE = HexColor("#edf3f6")
BORDER = HexColor("#ced9df")
c = canvas.Canvas(str(OUT), pagesize=(W,H))
c.setTitle("Pierson Team 28 - Cannon Robot Controller Cheat Sheet")
c.setAuthor("Pierson Robotics")

def text(x, y, message, size=9, color=INK, bold=False):
    c.setFillColor(color); c.setFont("Helvetica-Bold" if bold else "Helvetica",size)
    c.drawString(x,y,message)

def wrap(message, width, size=8.5, bold=False):
    font = "Helvetica-Bold" if bold else "Helvetica"
    words = message.split()
    lines=[]; line=""
    for word in words:
        attempt = (line+" "+word).strip()
        if stringWidth(attempt,font,size)>width and line:
            lines.append(line); line=word
        else: line=attempt
    if line: lines.append(line)
    return lines

def controller(x,y,w=160,h=68):
    c.setFillColor(PALE); c.setStrokeColor(BORDER); c.setLineWidth(1.3)
    p=c.beginPath()
    p.moveTo(x+20,y+h-10); p.curveTo(x+30,y+h+4,x+55,y+h,x+65,y+h-6)
    p.lineTo(x+w-65,y+h-6); p.curveTo(x+w-55,y+h,x+w-30,y+h+4,x+w-20,y+h-10)
    p.curveTo(x+w-8,y+h-20,x+w+3,y+8,x+w-9,y+2)
    p.curveTo(x+w-23,y-6,x+w-36,y+19,x+w-43,y+20)
    p.lineTo(x+43,y+20); p.curveTo(x+36,y+19,x+23,y-6,x+9,y+2)
    p.curveTo(x-3,y+8,x+8,y+h-20,x+20,y+h-10); p.close()
    c.drawPath(p,fill=1,stroke=1)
    c.setFillColor(MUTED)
    c.roundRect(x+18,y+h-1,35,5,2,fill=1,stroke=0)
    c.roundRect(x+w-53,y+h-1,35,5,2,fill=1,stroke=0)
    for sx,sy in [(x+40,y+43),(x+101,y+25)]:
        c.circle(sx,sy,9,fill=0,stroke=1); c.circle(sx,sy,4,fill=0,stroke=1)
    c.setFillColor(MUTED)
    c.rect(x+58,y+24,17,5,fill=1,stroke=0); c.rect(x+64,y+18,5,17,fill=1,stroke=0)
    for letter_,dx,dy,color in [("Y",0,11,"#bc8a0c"),("A",0,-11,"#218341"),("X",-11,0,"#246bb2"),("B",11,0,"#b93b3b")]:
        c.setFillColor(HexColor(color)); c.circle(x+125+dx,y+44+dy,6,fill=1,stroke=0)
        text(x+122.5+dx,y+41.5+dy,letter_,7,white,True)
    for dx in [73,87]:
        c.setFillColor(MUTED); c.circle(x+dx,y+49,3,fill=1,stroke=0)

def rows(x,y,width,data):
    for i,(label,description) in enumerate(data):
        lines=wrap(description,width-104,8.6)
        height=max(25,12*len(lines)+10)
        c.setFillColor(PALE if i%2==0 else white)
        c.rect(x,y-height,width,height,fill=1,stroke=0)
        text(x+8,y-15,label,8.7,INK,True)
        for j,line in enumerate(lines): text(x+104,y-15-j*11,line,8.6)
        y-=height
    return y

c.setFillColor(NAVY); c.rect(0,H-61,W,61,fill=1,stroke=0)
text(26,H-28,"PIERSON TEAM 28  |  T-SHIRT CANNON",19,white,True)
text(27,H-47,"Controller cheat sheet - pressure-mode software - December 11, 2026",9,HexColor("#dce8ef"))
left=26; right=407; col=359
text(left, H-84,"DRIVER  /  Controller 0",13,NAVY,True)
text(right,H-84,"OPERATOR  /  Controller 1",13,TEAL,True)
controller(left+97,H-165)
controller(right+97,H-165)
text(left,H-182,"Drive controls unchanged. No Driver rumble configured.",8,MUTED)
text(right,H-182,"Two short pulses = pressure and firing calibration READY.",8,MUTED)
driver=[
("Left stick","Field-centric driving: forward/back and left/right."),
("Right stick","Left/right turns the robot. Up/down is unused."),
("A - hold","Swerve wheel brake / X-lock."),
("B - hold","Point wheels using left-stick direction."),
("Left bumper","Reset field-centric heading to current orientation."),
("Back / Start","Alone: unused. Test combinations listed below."),
("Other inputs","X/Y alone, right bumper, both triggers, D-pad, both stick clicks and Guide: no robot action."),
]
operator=[
("Y / A - hold","Y raises; A lowers. Both or neither stops elevation."),
("X / B - press","X fills to SHORT PSI preset; B fills to LONG PSI preset."),
("Left trigger","Hold to arm the firing request."),
("Right trigger","Press while armed: ONE 180-degree firing cycle. Release does not stop the accepted cycle."),
("D-pad Left","Select MANUAL. Press X/B for each refill."),
("D-pad Right","Select AUTO. First fill needs X/B; after shots it reuses that preset."),
("Back - press","Stop fill/fire, cancel rumble, return to Manual. Does not vent, stop elevation, or stop driving."),
("Other inputs","Start, both bumpers, both sticks/clicks, D-pad Up/Down and Guide: no cannon action."),
]
yl=rows(left,H-192,col,driver)
yr=rows(right,H-192,col,operator)
bottom=min(yl,yr)-14
# A compact full-width reference strip below both tables.
c.setFillColor(NAVY); c.roundRect(26,bottom-49,W-52,49,5,fill=1,stroke=0)
text(36,bottom-15,"EVERY SHOT IS OPERATOR-TRIGGERED",10,white,True)
text(36,bottom-30,"Auto: complete shot -> stopped trigger + confirmed low PSI -> refill -> two pulses. Manual: press X/B to refill.",8.5,white)
text(36,bottom-43,"Release cannon buttons, triggers and D-pad after enable/reconnect. Mode changes while busy/faulted are rejected.",8.5,white)
testy=bottom-65
text(27,testy,"DRIVER TEST COMBINATIONS - TEST AREA ONLY; DO NOT USE DURING GAMES",9,NAVY,True)
text(27,testy-14,"Back + Y: dynamic forward   |   Back + X: dynamic reverse   |   Start + Y: slow ramp forward   |   Start + X: slow ramp reverse",8.2)
text(27,testy-27,"Hold both buttons to run drivetrain characterization; release ends the test. Normal Driver X/Y presses do nothing.",8.2)
footer=testy-44
text(27,footer,"COMMISSIONING DRAFT: Fill/fire remain locked until wiring, encoder, sensor and pressure settings are verified.",8.5,TEAL,True)
text(27,footer-13,"PSI presets are not yet calibrated. Back/disable does not vent pressure. On FAULT: inspect/depressurize before restarting.",8.2,MUTED)
assert footer-13 > 15, f"Page too crowded: footer={footer}"
c.showPage(); c.save()

# Editable companion: every input is enumerated, including test combinations.
md = "# Cannon robot controller cheat sheet\n\nCommissioning draft - December 11, 2026. Fill/fire remain inhibited pending verification.\n\n"
for title,data in [("Driver - controller 0",driver),("Operator - controller 1",operator)]:
    md += "## "+title+"\n\n| Input | Action |\n|---|---|\n"
    for label,description in data: md += "| "+label+" | "+description+" |\n"
    md += "\n"
md += "## Modes and feedback\n\nEvery shot requires LT held then a fresh RT press. Auto requires an initial X/B fill, then verifies the stopped trigger and low pressure before one refill. Manual requires X/B for each refill. Two short Operator pulses mean settled pressure and firing calibration are ready. Mode changes while busy/faulted are rejected. Release cannon controls and D-pad after enable/reconnect. No Driver rumble is configured.\n\n"
md += "## Driver test-only combinations\n\nBack+Y: dynamic forward; Back+X: dynamic reverse; Start+Y: slow ramp forward; Start+X: slow ramp reverse. Hold to run, release to end. Do not use during games.\n\n"
md += "## Commissioning\n\nPSI presets are unconfigured. Fill/fire remain inhibited until wiring, encoder, sensor and pressure calibration are verified. Back/disable does not vent. On FAULT, isolate/depressurize and inspect before restarting.\n"
(ROOT/"docs"/"CONTROLLER-CHEAT-SHEET.md").write_text(md,encoding="utf-8")
print(OUT)
