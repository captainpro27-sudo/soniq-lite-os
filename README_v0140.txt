0.14.0 Hardware Independence Prototype (based on tested 0.13.1)
System / recovery > Launcher transition > Hardware independence.
Probe resolves vendor APIs and reads current HDMI; it does not prove write permission.
Native HDMI launches RootActivity directly if configured HDMI already selected.
Optional confirmed scale trial uses factory full-screen window values but omits mute calls for safety. No boot changes or factory package changes. Existing boot cooperation remains. No claim of independence before isolation tests. Not compiled or device-tested here.
