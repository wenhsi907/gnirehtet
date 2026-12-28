/*
 * Copyright (C) 2017 Genymobile
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

pub const PARAM_NONE: u8 = 0;
pub const PARAM_SERIAL: u8 = 1;
pub const PARAM_DNS_SERVERS: u8 = 1 << 1;
pub const PARAM_ROUTES: u8 = 1 << 2;
pub const PARAM_PORT: u8 = 1 << 3;

pub const PARAM_STOP_ON_DISCONNECT: u8 = 1 << 4;
pub const PARAM_INHERIT_NETWORK: u8 = 1 << 5;

pub const DEFAULT_PORT: u16 = 31416;

#[derive(Clone)]
pub struct CommandLineArguments {
    pub inherit_network: bool,
    pub stop_on_disconnect: bool,
    serial: Option<String>,
    dns_servers: Option<String>,
    routes: Option<String>,
    port: u16,
}

impl CommandLineArguments {
    // simple String as errors is sufficient, we never need to inspect them
    pub fn parse<S: Into<String>>(accepted_parameters: u8, args: Vec<S>) -> Result<Self, String> {
        let mut inherit_network = false;
        let mut stop_on_disconnect = false;
        let mut serial = None;
        let mut dns_servers = None;
        let mut routes = None;
        let mut port = 0;

        let mut iter = args.into_iter();
        while let Some(arg) = iter.next() {
            let arg = arg.into();
            if arg == "--inherit-network" {
                if accepted_parameters & PARAM_INHERIT_NETWORK == 0 || inherit_network {
                    return Err(String::from("Unexpected or duplicate --inherit-network"));
                }
                inherit_network = true;
            } else if arg == "--stop-on-disconnect" {
                if accepted_parameters & PARAM_STOP_ON_DISCONNECT == 0 || stop_on_disconnect {
                    return Err(String::from("Unexpected or duplicate --stop-on-disconnect"));
                }
                stop_on_disconnect = true;
            } else if (accepted_parameters & PARAM_DNS_SERVERS) != 0 && "-d" == arg {
                if dns_servers.is_some() {
                    return Err(String::from("DNS servers already set"));
                }
                if let Some(value) = iter.next() {
                    dns_servers = Some(value.into());
                } else {
                    return Err(String::from("Missing -d parameter"));
                }
            } else if (accepted_parameters & PARAM_ROUTES) != 0 && "-r" == arg {
                if routes.is_some() {
                    return Err(String::from("Routes already set"));
                }
                if let Some(value) = iter.next() {
                    routes = Some(value.into());
                } else {
                    return Err(String::from("Missing -r parameter"));
                }
            } else if (accepted_parameters & PARAM_PORT) != 0 && "-p" == arg {
                if port != 0 {
                    return Err(String::from("Port already set"));
                }
                if let Some(value) = iter.next() {
                    port = value
                        .into()
                        .parse()
                        .map_err(|_| String::from("Invalid port"))?;
                    if port == 0 {
                        return Err(String::from("Invalid port: 0"));
                    }
                } else {
                    return Err(String::from("Missing -p parameter"));
                }
            } else if (accepted_parameters & PARAM_SERIAL) != 0 && serial.is_none() {
                serial = Some(arg);
            } else {
                return Err(format!("Unexpected argument: \"{}\"", arg));
            }
        }
        if port == 0 {
            port = DEFAULT_PORT;
        }
        Ok(Self {
            inherit_network,
            stop_on_disconnect,
            serial,
            dns_servers,
            routes,
            port,
        })
    }

    pub fn serial(&self) -> Option<&str> {
        self.serial.as_deref()
    }

    pub fn dns_servers(&self) -> Option<&str> {
        self.dns_servers.as_deref()
    }

    pub fn routes(&self) -> Option<&str> {
        self.routes.as_deref()
    }

    pub fn port(&self) -> u16 {
        self.port
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    const ACCEPT_ALL: u8 = PARAM_SERIAL | PARAM_DNS_SERVERS | PARAM_ROUTES;

    #[test]
    fn disconnect_option_is_explicit() {
        let mask = ACCEPT_ALL | PARAM_STOP_ON_DISCONNECT;
        let flag = "--stop-on-disconnect";
        assert!(
            !CommandLineArguments::parse(mask, vec!["abc"])
                .unwrap()
                .stop_on_disconnect
        );
        let args = CommandLineArguments::parse(mask, vec![flag, "abc"]).unwrap();
        assert!(args.stop_on_disconnect);
        assert_eq!(args.serial(), Some("abc"));
        assert!(CommandLineArguments::parse(mask, vec![flag, flag]).is_err());
        assert!(CommandLineArguments::parse(ACCEPT_ALL, vec![flag]).is_err());
    }

    #[test]
    fn inherit_network_is_explicit_and_independent() {
        let mask = ACCEPT_ALL | PARAM_INHERIT_NETWORK | PARAM_STOP_ON_DISCONNECT;
        let flag = "--inherit-network";
        let normal = CommandLineArguments::parse(mask, vec!["--stop-on-disconnect"]).unwrap();
        assert!(!normal.inherit_network);
        let args = CommandLineArguments::parse(mask, vec!["abc", flag]).unwrap();
        assert!(args.inherit_network);
        assert!(!args.stop_on_disconnect);
        assert_eq!(args.serial(), Some("abc"));
        assert!(CommandLineArguments::parse(mask, vec![flag, flag]).is_err());
        assert!(CommandLineArguments::parse(ACCEPT_ALL, vec![flag]).is_err());
    }

    #[test]
    fn test_no_args() {
        let args = CommandLineArguments::parse(ACCEPT_ALL, Vec::<&str>::new()).unwrap();
        assert!(args.serial.is_none());
        assert!(args.dns_servers.is_none());
    }

    #[test]
    fn test_serial_only() {
        let raw_args = vec!["myserial"];
        let args = CommandLineArguments::parse(ACCEPT_ALL, raw_args).unwrap();
        assert_eq!("myserial", args.serial.unwrap());
    }

    #[test]
    fn test_invalid_paramater() {
        let raw_args = vec!["myserial", "other"];
        assert!(CommandLineArguments::parse(ACCEPT_ALL, raw_args).is_err());
    }

    #[test]
    fn test_dns_servers_only() {
        let raw_args = vec!["-d", "8.8.8.8"];
        let args = CommandLineArguments::parse(ACCEPT_ALL, raw_args).unwrap();
        assert!(args.serial.is_none());
        assert_eq!("8.8.8.8", args.dns_servers.unwrap());
    }

    #[test]
    fn test_serial_and_dns_servers() {
        let raw_args = vec!["myserial", "-d", "8.8.8.8"];
        let args = CommandLineArguments::parse(ACCEPT_ALL, raw_args).unwrap();
        assert_eq!("myserial", args.serial.unwrap());
        assert_eq!("8.8.8.8", args.dns_servers.unwrap());
    }

    #[test]
    fn test_dns_servers_and_serial() {
        let raw_args = vec!["-d", "8.8.8.8", "myserial"];
        let args = CommandLineArguments::parse(ACCEPT_ALL, raw_args).unwrap();
        assert_eq!("myserial", args.serial.unwrap());
        assert_eq!("8.8.8.8", args.dns_servers.unwrap());
    }

    #[test]
    fn test_serial_with_no_dns_servers_parameter() {
        let raw_args = vec!["myserial", "-d"];
        assert!(CommandLineArguments::parse(ACCEPT_ALL, raw_args).is_err());
    }

    #[test]
    fn test_no_dns_servers_parameter() {
        let raw_args = vec!["-d"];
        assert!(CommandLineArguments::parse(ACCEPT_ALL, raw_args).is_err());
    }

    #[test]
    fn test_routes_parameter() {
        let raw_args = vec!["-r", "1.2.3.0/24"];
        let args = CommandLineArguments::parse(ACCEPT_ALL, raw_args).unwrap();
        assert_eq!("1.2.3.0/24", args.routes.unwrap());
    }

    #[test]
    fn test_no_routes_parameter() {
        let raw_args = vec!["-r"];
        assert!(CommandLineArguments::parse(ACCEPT_ALL, raw_args).is_err());
    }
}
