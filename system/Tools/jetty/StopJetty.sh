#!/bin/bash

scriptname="$(basename "$0")"
DIR="$( cd "$( dirname "${BASH_SOURCE[0]}" )" && pwd )"

rxDir=$(dirname ${DIR})
echo rxDir=$rxDir

JETTY_BASE=${DIR}/base
echo JETTY_BASE=$JETTY_BASE

PID=0

#  Check if service is running and get the PID
function check_pid {
	if [ -f "${PID_FILE}" ];then
		testpid=$(<"$PID_FILE")
		if ps -p $testpid >/dev/null 2>&1 ; then
			PID=$testpid
		else
			echo "Stale PID file found at ${PID_FILE}"
			echo "Process $testpid is not running"
			rm -f ${PID_FILE}
		fi  
	fi
}

#  Check if a PID's /proc/<pid>/cmdline belongs to a Java/Jetty process for this install
function cmdline_matches_install {
	local pid="$1"
	local args exe
	[ -r "/proc/${pid}/cmdline" ] || return 1
	args=$(tr '\0' '\n' < "/proc/${pid}/cmdline" 2>/dev/null) || return 1
	[ -n "$args" ] || return 1
	exe=$(printf '%s\n' "$args" | head -n 1)
	case "$exe" in
		*java*) ;;
		*) return 1 ;;
	esac
	if printf '%s\n' "$args" | grep -Fxq -- "-Djetty.base=${JETTY_BASE}"; then
		return 0
	fi
	if printf '%s\n' "$args" | grep -Fxq -- "-Djetty_perc_defaults=${DIR}/defaults"; then
		return 0
	fi
	if printf '%s\n' "$args" | grep -Fxq -- "-Drxdeploydir=${rxDir}" && \
	   printf '%s\n' "$args" | grep -Fq -- "jetty"; then
		return 0
	fi
	return 1
}

#  Find all running Jetty PIDs for this install (forked --exec server JVMs first,
#  then start.jar launcher PIDs).
function find_all_jetty_pids {
	local p child_pid
	local -a server_pids=()
	local -a launcher_pids=()
	local -A seen=()

	_record_pid() {
		local cand="$1"
		[ -n "$cand" ] && [ -z "${seen[$cand]+x}" ] || return 0
		ps -p "$cand" >/dev/null 2>&1 || return 0
		seen[$cand]=1
		if [ -r "/proc/${cand}/cmdline" ] && tr '\0' '\n' < "/proc/${cand}/cmdline" 2>/dev/null | grep -Fq -- "start.jar"; then
			launcher_pids+=("$cand")
		else
			server_pids+=("$cand")
		fi
	}

	if [ "${PID}" -gt 0 ] && cmdline_matches_install "${PID}"; then
		for child_pid in $(pgrep -P "${PID}" 2>/dev/null); do
			if cmdline_matches_install "$child_pid"; then
				_record_pid "$child_pid"
			fi
		done
		_record_pid "${PID}"
	fi

	for proc_dir in /proc/[0-9]*; do
		p="${proc_dir##*/}"
		if cmdline_matches_install "$p"; then
			_record_pid "$p"
		fi
	done

	for p in "${server_pids[@]}" "${launcher_pids[@]}"; do
		echo "$p"
	done
}

#  Stop a single PID with SIGTERM, escalating to SIGKILL after STOP_TIMEOUT (default 60s)
function stop_pid {
	local target_pid="$1"
	local timeout="${STOP_TIMEOUT:-60}"
	local counter=0

	ps -p "${target_pid}" >/dev/null 2>&1 || return 0
	echo "Stopping Jetty process PID ${target_pid}..."
	kill -TERM "${target_pid}" 2>/dev/null || true

	while [ "$counter" -lt "$timeout" ]; do
		if ! ps -p "${target_pid}" >/dev/null 2>&1; then
			return 0
		fi
		sleep 1
		counter=$((counter + 1))
		if [ $((counter % 5)) -eq 0 ]; then
			echo "Waiting for Jetty PID ${target_pid} to stop... (${counter}s)"
		fi
	done

	if ps -p "${target_pid}" >/dev/null 2>&1; then
		echo "Jetty PID ${target_pid} did not stop gracefully, forcing shutdown..."
		kill -KILL "${target_pid}" 2>/dev/null || true
		sleep 2
		if ps -p "${target_pid}" >/dev/null 2>&1; then
			echo "ERROR: Failed to stop Jetty process ${target_pid}"
			return 1
		fi
	fi
	return 0
}

##  Checking User and change to correct user if running under root or sudo
RX_USER=$(ls -ld ${rxDir} | awk '{print $3}')
if [ "${RX_USER}" != `whoami` ];then
	if [ $UID -eq 0 ]; then
		#rerun script changing user
		exec su "${RX_USER}" -- "$0" "$@"
	fi
	echo "You must run as root or the user \""${RX_USER}"\" that owns the root directory ${rxDir}"
	exit 1 
fi

PID_FILE="${JETTY_BASE}/etc/running.pid"

check_pid 

runningOnConsole=false
if [ ${PID} -gt 0 ]; then
	runningOnConsole=true
fi

## Find if this instance has been installed as a service
while read -r line; do
	service=$(basename ${line})
	serviceHome=$(bash -c "source ${line} >/dev/null 2>&1 ; echo \${JETTY_BASE}")
	echo "Found Jetty service $service in $line pointing to jetty base $serviceHome"
	if [ "$serviceHome" == "$JETTY_BASE" ]; then
		currentService=$service
	fi 
done < <(grep -l /etc/default/* -e 'JETTY_BASE' 2>/dev/null)

if [ ! -z $currentService ]; then
	PID_FILE="/var/run/rxjetty/${currentService}/rxjetty.pid"
	check_pid  
	echo
	echo "This instance is installed as service ${currentService}"
fi

mapfile -t ALL_PIDS < <(find_all_jetty_pids)

if [ ${#ALL_PIDS[@]} -eq 0 ]; then
	echo "Jetty is not running"
	rm -f "${PID_FILE}"
	exit 0
fi

for target_pid in "${ALL_PIDS[@]}"; do
	stop_pid "$target_pid" || exit 1
done

# Re-check for any remaining matching JVMs
PID=0
mapfile -t REM_PIDS < <(find_all_jetty_pids)
if [ ${#REM_PIDS[@]} -gt 0 ]; then
	for target_pid in "${REM_PIDS[@]}"; do
		stop_pid "$target_pid" || exit 1
	done
fi

mapfile -t STILL_ALIVE < <(find_all_jetty_pids)
if [ ${#STILL_ALIVE[@]} -gt 0 ]; then
	echo "ERROR: Jetty PID(s) ${STILL_ALIVE[*]} still alive"
	exit 1
fi

rm -f "${PID_FILE}"
echo "Jetty stopped successfully"
